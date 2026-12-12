
package com.rupix.service;

import com.rupix.database.DatabaseConnection;
import com.rupix.exception.InsufficientBalanceException;
import com.rupix.exception.InvalidAmountException;
import com.rupix.model.Transaction;
import com.rupix.model.Wallet;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class PaymentService {

    private final WalletService walletService;

    private final ArrayList<Transaction> transactions =
            new ArrayList<>();

    public PaymentService(WalletService walletService) {

        if (walletService == null) {
            throw new IllegalArgumentException(
                    "WalletService cannot be null."
            );
        }

        this.walletService = walletService;

        loadTransactionData();
    }

    // 1. Transfer money between two wallets
    public Transaction transfer(
            String senderUpi,
            String receiverUpi,
            long amountPaise
    ) {

        if (amountPaise <= 0) {
            throw new InvalidAmountException(
                    "Transfer amount must be greater than zero."
            );
        }

        if (senderUpi == null || receiverUpi == null) {
            throw new IllegalArgumentException(
                    "UPI IDs cannot be null."
            );
        }

        senderUpi = senderUpi.trim().toLowerCase();
        receiverUpi = receiverUpi.trim().toLowerCase();

        if (senderUpi.equals(receiverUpi)) {
            throw new IllegalArgumentException(
                    "Cannot transfer money to the same wallet."
            );
        }

        synchronized (walletService.getBalanceLock()) {

            Wallet sender = walletService.getWallet(senderUpi);
            Wallet receiver = walletService.getWallet(receiverUpi);

            String balanceSQL =
                    "SELECT upi_id, balance_paise FROM wallets " +
                            "WHERE upi_id IN (?, ?) ORDER BY upi_id FOR UPDATE";

            String updateSQL =
                    "UPDATE wallets SET balance_paise = ? WHERE upi_id = ?";

            String transactionSQL =
                    "INSERT INTO transactions " +
                            "(transaction_id, sender_upi, receiver_upi, " +
                            "amount_paise, status, transaction_time) " +
                            "VALUES (?, ?, ?, ?, ?, ?)";

            Transaction transaction = new Transaction(
                    senderUpi,
                    receiverUpi,
                    amountPaise,
                    "SUCCESS"
            );

            try (Connection connection =
                         DatabaseConnection.getConnection()) {

                connection.setAutoCommit(false);

                try {

                    long senderBalance = -1;
                    long receiverBalance = -1;

                    // Lock and read both wallet balances
                    try (PreparedStatement statement =
                                 connection.prepareStatement(balanceSQL)) {

                        statement.setString(1, senderUpi);
                        statement.setString(2, receiverUpi);

                        try (ResultSet resultSet =
                                     statement.executeQuery()) {

                            while (resultSet.next()) {

                                String upi =
                                        resultSet.getString("upi_id");

                                long balance =
                                        resultSet.getLong("balance_paise");

                                if (upi.equals(senderUpi)) {
                                    senderBalance = balance;
                                }

                                if (upi.equals(receiverUpi)) {
                                    receiverBalance = balance;
                                }
                            }
                        }
                    }

                    if (senderBalance < 0 || receiverBalance < 0) {
                        throw new IllegalArgumentException(
                                "Sender or receiver wallet not found."
                        );
                    }

                    if (senderBalance < amountPaise) {
                        throw new InsufficientBalanceException(
                                "Insufficient wallet balance."
                        );
                    }

                    long newSenderBalance =
                            senderBalance - amountPaise;

                    long newReceiverBalance =
                            Math.addExact(receiverBalance, amountPaise);

                    // Update sender and receiver balances
                    try (PreparedStatement statement =
                                 connection.prepareStatement(updateSQL)) {

                        statement.setLong(1, newSenderBalance);
                        statement.setString(2, senderUpi);
                        statement.executeUpdate();

                        statement.setLong(1, newReceiverBalance);
                        statement.setString(2, receiverUpi);
                        statement.executeUpdate();
                    }

                    // Save transaction details
                    try (PreparedStatement statement =
                                 connection.prepareStatement(transactionSQL)) {

                        statement.setString(
                                1, transaction.getTransactionId()
                        );

                        statement.setString(2, senderUpi);
                        statement.setString(3, receiverUpi);
                        statement.setLong(4, amountPaise);
                        statement.setString(5, "SUCCESS");

                        statement.setTimestamp(
                                6,
                                Timestamp.valueOf(transaction.getTimestamp())
                        );

                        statement.executeUpdate();
                    }

                    // Commit all database changes together
                    connection.commit();

                } catch (Exception e) {

                    connection.rollback();

                    throw e;
                }

            } catch (SQLException e) {

                throw new IllegalStateException(
                        "Transfer could not be saved. Please retry.",
                        e
                );

            }

            // Update in-memory wallet objects after successful commit
            sender.debit(amountPaise);
            receiver.credit(amountPaise);

            transactions.add(transaction);

            return transaction;
        }
    }

    // 2. Get transaction history for a user
    public List<Transaction> getTransactionHistory(String upiId) {

        if (upiId == null) {
            throw new IllegalArgumentException(
                    "UPI ID cannot be null."
            );
        }

        String normalizedUpi = upiId.trim().toLowerCase();

        synchronized (walletService.getBalanceLock()) {

            List<Transaction> history = new ArrayList<>();

            for (Transaction transaction : transactions) {

                if (transaction.getSenderUpi().equals(normalizedUpi)
                        || transaction.getReceiverUpi().equals(normalizedUpi)) {

                    history.add(transaction);
                }
            }

            return history;
        }
    }

    // 3. Get all transactions
    public List<Transaction> getAllTransactions() {

        synchronized (walletService.getBalanceLock()) {
            return new ArrayList<>(transactions);
        }
    }

    // 4. Load transaction history from MySQL
    private void loadTransactionData() {

        String sql =
                "SELECT transaction_id, sender_upi, receiver_upi, " +
                        "amount_paise, status, transaction_time " +
                        "FROM transactions";

        synchronized (walletService.getBalanceLock()) {

            try (Connection connection =
                         DatabaseConnection.getConnection();
                 PreparedStatement statement =
                         connection.prepareStatement(sql);
                 ResultSet resultSet = statement.executeQuery()) {

                while (resultSet.next()) {

                    String transactionId =
                            resultSet.getString("transaction_id");

                    String senderUpi =
                            resultSet.getString("sender_upi");

                    String receiverUpi =
                            resultSet.getString("receiver_upi");

                    long amountPaise =
                            resultSet.getLong("amount_paise");

                    String status =
                            resultSet.getString("status");

                    Timestamp timestamp =
                            resultSet.getTimestamp("transaction_time");

                    if (amountPaise <= 0 || timestamp == null) {
                        throw new IllegalStateException(
                                "Invalid saved transaction data."
                        );
                    }

                    LocalDateTime transactionTime =
                            timestamp.toLocalDateTime();

                    Transaction transaction = new Transaction(
                            transactionId,
                            senderUpi,
                            receiverUpi,
                            amountPaise,
                            status,
                            transactionTime
                    );

                    transactions.add(transaction);
                }

            } catch (SQLException e) {

                throw new IllegalStateException(
                        "Could not load transactions from MySQL.",
                        e
                );
            }
        }
    }
}
