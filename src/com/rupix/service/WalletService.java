
package com.rupix.service;

import com.rupix.database.DatabaseConnection;
import com.rupix.exception.InvalidAmountException;
import com.rupix.model.User;
import com.rupix.model.Wallet;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.HashMap;
import java.util.HashSet;
import java.util.UUID;

public class WalletService {

    private final HashMap<String, User> users = new HashMap<>();
    private final HashMap<String, Wallet> wallets = new HashMap<>();
    private final HashSet<String> registeredUpiIds = new HashSet<>();

    private final Object balanceLock = new Object();

    public WalletService() {
        loadWalletData();
    }

    // 1. Register a new user and wallet
    public User registerUser(String name, String upiId) {

        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Name cannot be empty.");
        }

        if (upiId == null ||
                !upiId.trim().toLowerCase().matches("[a-z0-9._-]+@rupix")) {
            throw new IllegalArgumentException(
                    "Invalid UPI ID. Example: user@rupix"
            );
        }

        upiId = upiId.trim().toLowerCase();

        synchronized (balanceLock) {

            if (registeredUpiIds.contains(upiId)) {
                throw new IllegalArgumentException(
                        "UPI ID already registered."
                );
            }

            String userId = UUID.randomUUID().toString();
            String walletId = UUID.randomUUID().toString();

            User user = new User(userId, name.trim(), upiId);
            Wallet wallet = new Wallet(walletId, upiId);

            String userSQL =
                    "INSERT INTO users (user_id, name, upi_id) VALUES (?, ?, ?)";

            String walletSQL =
                    "INSERT INTO wallets (wallet_id, upi_id, balance_paise) VALUES (?, ?, ?)";

            try (Connection connection = DatabaseConnection.getConnection()) {

                connection.setAutoCommit(false);

                try (PreparedStatement userStatement =
                             connection.prepareStatement(userSQL);
                     PreparedStatement walletStatement =
                             connection.prepareStatement(walletSQL)) {

                    userStatement.setString(1, userId);
                    userStatement.setString(2, name.trim());
                    userStatement.setString(3, upiId);
                    userStatement.executeUpdate();

                    walletStatement.setString(1, walletId);
                    walletStatement.setString(2, upiId);
                    walletStatement.setLong(3, 0);
                    walletStatement.executeUpdate();

                    connection.commit();

                } catch (SQLException e) {
                    connection.rollback();
                    throw e;
                }

            } catch (SQLException e) {
                throw new IllegalStateException(
                        "Could not register user in database.", e
                );
            }

            users.put(upiId, user);
            wallets.put(upiId, wallet);
            registeredUpiIds.add(upiId);

            return user;
        }
    }

    // 2. Get user details
    public User getUser(String upiId) {
        synchronized (balanceLock) {
            return users.get(normalizeUpi(upiId));
        }
    }

    // 3. Get wallet details
    public Wallet getWallet(String upiId) {

        synchronized (balanceLock) {

            Wallet wallet = wallets.get(normalizeUpi(upiId));

            if (wallet == null) {
                throw new IllegalArgumentException(
                        "Wallet not found for UPI ID: " + upiId
                );
            }

            return wallet;
        }
    }

    // 4. Get wallet balance
    public long getBalance(String upiId) {
        synchronized (balanceLock) {
            return getWallet(upiId).getBalancePaise();
        }
    }

    // 5. Add money to wallet
    public void addMoney(String upiId, long amountPaise) {

        if (amountPaise <= 0) {
            throw new InvalidAmountException(
                    "Amount must be greater than zero."
            );
        }

        synchronized (balanceLock) {

            Wallet wallet = getWallet(upiId);

            long oldBalance = wallet.getBalancePaise();
            long newBalance = Math.addExact(oldBalance, amountPaise);

            String sql =
                    "UPDATE wallets SET balance_paise = ? WHERE upi_id = ?";

            try (Connection connection = DatabaseConnection.getConnection();
                 PreparedStatement statement =
                         connection.prepareStatement(sql)) {

                statement.setLong(1, newBalance);
                statement.setString(2, wallet.getUpiId());

                int rows = statement.executeUpdate();

                if (rows != 1) {
                    throw new SQLException("Wallet was not updated.");
                }

                wallet.credit(amountPaise);

            } catch (SQLException e) {
                throw new IllegalStateException(
                        "Could not update wallet balance.", e
                );
            }
        }
    }

    // 6. Shared lock used by PaymentService
    public Object getBalanceLock() {
        return balanceLock;
    }

    // 7. Save wallet balances to MySQL
    public void saveBalances() {

        synchronized (balanceLock) {

            String sql =
                    "UPDATE wallets SET balance_paise = ? WHERE upi_id = ?";

            try (Connection connection = DatabaseConnection.getConnection();
                 PreparedStatement statement =
                         connection.prepareStatement(sql)) {

                for (Wallet wallet : wallets.values()) {

                    statement.setLong(1, wallet.getBalancePaise());
                    statement.setString(2, wallet.getUpiId());

                    statement.addBatch();
                }

                statement.executeBatch();

            } catch (SQLException e) {
                throw new IllegalStateException(
                        "Could not save wallet balances.", e
                );
            }
        }
    }

    // 8. Load users and wallets from MySQL
    private void loadWalletData() {

        String sql =
                "SELECT u.user_id, u.name, u.upi_id, " +
                        "w.wallet_id, w.balance_paise " +
                        "FROM users u " +
                        "JOIN wallets w ON u.upi_id = w.upi_id";

        synchronized (balanceLock) {

            try (Connection connection = DatabaseConnection.getConnection();
                 PreparedStatement statement =
                         connection.prepareStatement(sql);
                 ResultSet resultSet = statement.executeQuery()) {

                while (resultSet.next()) {

                    String userId = resultSet.getString("user_id");
                    String name = resultSet.getString("name");
                    String upiId = resultSet.getString("upi_id");
                    String walletId = resultSet.getString("wallet_id");

                    long balance = resultSet.getLong("balance_paise");

                    if (balance < 0 || wallets.containsKey(upiId)) {
                        throw new IllegalStateException(
                                "Invalid or duplicate wallet record."
                        );
                    }

                    User user = new User(userId, name, upiId);
                    Wallet wallet = new Wallet(walletId, upiId);

                    if (balance > 0) {
                        wallet.credit(balance);
                    }

                    users.put(upiId, user);
                    wallets.put(upiId, wallet);
                    registeredUpiIds.add(upiId);
                }

            } catch (SQLException e) {
                throw new IllegalStateException(
                        "Could not load wallet data from MySQL.", e
                );
            }
        }
    }

    // 9. Normalize UPI ID
    private String normalizeUpi(String upiId) {

        if (upiId == null) {
            throw new IllegalArgumentException(
                    "UPI ID cannot be null."
            );
        }

        return upiId.trim().toLowerCase();
    }
}
