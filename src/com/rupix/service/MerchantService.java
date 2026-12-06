
package com.rupix.service;

import com.rupix.database.DatabaseConnection;
import com.rupix.model.Merchant;
import com.rupix.exception.InvalidMerchantException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class MerchantService {

    private final List<Merchant> merchants = new ArrayList<>();

    public MerchantService() {
        loadMerchants();
    }

    // 1. Register a new merchant
    public synchronized Merchant registerMerchant(
            String name,
            String upiId
    ) {

        if (name == null || name.trim().isEmpty()
                || name.contains("|") || name.contains("\n")) {

            throw new InvalidMerchantException(
                    "Invalid merchant name."
            );
        }

        if (upiId == null ||
                !upiId.trim().matches("[a-zA-Z0-9._-]+@rupix")) {

            throw new InvalidMerchantException(
                    "Invalid UPI ID."
            );
        }

        upiId = upiId.trim().toLowerCase();

        if (findMerchantByUpiId(upiId) != null) {
            throw new InvalidMerchantException(
                    "Merchant already registered."
            );
        }

        String merchantId = UUID.randomUUID().toString();

        Merchant merchant = new Merchant(
                merchantId,
                name.trim(),
                upiId
        );

        String sql =
                "INSERT INTO merchants " +
                        "(merchant_id, name, upi_id, active) " +
                        "VALUES (?, ?, ?, ?)";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, merchantId);
            statement.setString(2, name.trim());
            statement.setString(3, upiId);
            statement.setBoolean(4, merchant.isActive());

            statement.executeUpdate();

            merchants.add(merchant);

            return merchant;

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Could not register merchant in database.", e
            );
        }
    }

    // 2. Find merchant by ID
    public synchronized Merchant findMerchantById(
            String merchantId
    ) {

        for (Merchant merchant : merchants) {

            if (merchant.getMerchantId().equals(merchantId)) {
                return merchant;
            }
        }

        return null;
    }

    // 3. Find merchant by UPI ID
    public synchronized Merchant findMerchantByUpiId(
            String upiId
    ) {

        if (upiId == null) {
            return null;
        }

        for (Merchant merchant : merchants) {

            if (merchant.getUpiId().equalsIgnoreCase(upiId.trim())) {
                return merchant;
            }
        }

        return null;
    }

    // 4. Get all merchants
    public synchronized List<Merchant> getAllMerchants() {

        return new ArrayList<>(merchants);
    }

    // 5. Load merchants from MySQL
    private void loadMerchants() {

        String sql =
                "SELECT merchant_id, name, upi_id, active " +
                        "FROM merchants";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {

                String merchantId =
                        resultSet.getString("merchant_id");

                String name =
                        resultSet.getString("name");

                String upiId =
                        resultSet.getString("upi_id");

                boolean active =
                        resultSet.getBoolean("active");

                Merchant merchant = new Merchant(
                        merchantId,
                        name,
                        upiId
                );

                merchant.setActive(active);

                merchants.add(merchant);
            }

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Could not load merchants from MySQL.", e
            );
        }
    }
}
