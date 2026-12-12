
package com.rupix.service;

import com.rupix.database.DatabaseConnection;
import com.rupix.model.Merchant;
import com.rupix.model.MerchantPayment;
import com.rupix.model.Settlement;
import com.rupix.exception.InvalidMerchantException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class SettlementService {

    private static final double MDR_RATE = 0.02;

    private final MerchantService merchantService;
    private final List<MerchantPayment> payments = new ArrayList<>();
    private final List<Settlement> settlements = new ArrayList<>();

    public SettlementService(MerchantService merchantService) {
        this.merchantService = merchantService;
        loadPayments();
        loadSettlements();
    }

    // Record a merchant payment in MySQL
    public synchronized MerchantPayment recordPayment(
            int paymentId,
            String merchantId,
            String customerUpi,
            long amountPaise) {

        Merchant merchant = merchantService.findMerchantById(merchantId);

        if (merchant == null || !merchant.isActive()) {
            throw new InvalidMerchantException("Invalid or inactive merchant.");
        }

        if (amountPaise <= 0) {
            throw new IllegalArgumentException("Amount must be positive.");
        }

        for (MerchantPayment p : payments) {
            if (p.getPaymentId() == paymentId) {
                throw new IllegalArgumentException("Duplicate payment ID.");
            }
        }

        MerchantPayment payment = new MerchantPayment(
                paymentId, merchantId, customerUpi, amountPaise
        );

        String sql = "INSERT INTO merchant_payments " +
                "(payment_id, merchant_id, customer_upi, amount_paise, payment_time, status) " +
                "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, payment.getPaymentId());
            ps.setString(2, payment.getMerchantId());
            ps.setString(3, payment.getCustomerUpi());
            ps.setLong(4, payment.getAmountPaise());
            ps.setTimestamp(5, Timestamp.valueOf(payment.getPaymentTime()));
            ps.setString(6, payment.getStatus());

            ps.executeUpdate();

            payments.add(payment);
            return payment;

        } catch (SQLException e) {
            throw new RuntimeException("Could not record merchant payment.", e);
        }
    }

    // Calculate Merchant Discount Rate (2%)
    public long calculateMDR(long amountPaise) {

        if (amountPaise <= 0) {
            throw new IllegalArgumentException("Invalid amount.");
        }

        return Math.round(amountPaise * MDR_RATE);
    }

    // Process settlement and update payment status
    public synchronized Settlement processSettlement(int paymentId) {

        MerchantPayment payment = null;

        for (MerchantPayment p : payments) {
            if (p.getPaymentId() == paymentId) {
                payment = p;
                break;
            }
        }

        if (payment == null) {
            throw new IllegalArgumentException("Payment not found.");
        }

        if (!"SUCCESS".equals(payment.getStatus())) {
            throw new IllegalStateException("Payment already processed.");
        }

        long mdr = calculateMDR(payment.getAmountPaise());

        Connection con = null;

        try {
            con = DatabaseConnection.getConnection();
            con.setAutoCommit(false);

            // Lock the payment row while processing
            String checkSql =
                    "SELECT status FROM merchant_payments " +
                            "WHERE payment_id = ? FOR UPDATE";

            try (PreparedStatement checkPs = con.prepareStatement(checkSql)) {
                checkPs.setInt(1, paymentId);

                try (ResultSet rs = checkPs.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalArgumentException("Payment not found.");
                    }

                    if (!"SUCCESS".equals(rs.getString("status"))) {
                        throw new IllegalStateException("Payment already processed.");
                    }
                }
            }

            // Generate the next settlement ID
            int settlementId;

            String idSql =
                    "SELECT COALESCE(MAX(settlement_id), 0) + 1 AS next_id " +
                            "FROM settlements";

            try (PreparedStatement idPs = con.prepareStatement(idSql);
                 ResultSet rs = idPs.executeQuery()) {

                rs.next();
                settlementId = rs.getInt("next_id");
            }

            Settlement settlement = new Settlement(
                    settlementId,
                    payment.getMerchantId(),
                    payment.getAmountPaise(),
                    mdr
            );

            // Insert settlement
            String insertSql =
                    "INSERT INTO settlements " +
                            "(settlement_id, merchant_id, total_amount_paise, " +
                            "mdr_paise, net_amount_paise, settlement_time, status) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?)";

            try (PreparedStatement insertPs = con.prepareStatement(insertSql)) {

                insertPs.setInt(1, settlement.getSettlementId());
                insertPs.setString(2, settlement.getMerchantId());
                insertPs.setLong(3, settlement.getTotalAmountPaise());
                insertPs.setLong(4, settlement.getMdrPaise());
                insertPs.setLong(5, settlement.getNetAmountPaise());
                insertPs.setTimestamp(6,
                        Timestamp.valueOf(settlement.getSettlementTime()));
                insertPs.setString(7, settlement.getStatus());

                insertPs.executeUpdate();
            }

            // Update payment status
            String updateSql =
                    "UPDATE merchant_payments " +
                            "SET status = ? WHERE payment_id = ?";

            try (PreparedStatement updatePs = con.prepareStatement(updateSql)) {
                updatePs.setString(1, "SETTLEMENT_PENDING");
                updatePs.setInt(2, paymentId);
                updatePs.executeUpdate();
            }

            con.commit();

            // Update in-memory data only after successful commit
            payment.setStatus("SETTLEMENT_PENDING");
            settlements.add(settlement);

            return settlement;

        } catch (Exception e) {

            if (con != null) {
                try {
                    con.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
            }

            throw new RuntimeException("Could not process settlement.", e);

        } finally {

            if (con != null) {
                try {
                    con.setAutoCommit(true);
                    con.close();
                } catch (SQLException e) {
                    System.out.println("Database connection closing error.");
                }
            }
        }
    }

    // Return all settlements
    public synchronized List<Settlement> getAllSettlements() {
        return new ArrayList<>(settlements);
    }

    // Return all merchant payments
    public synchronized List<MerchantPayment> getAllPayments() {
        return new ArrayList<>(payments);
    }

    // Load merchant payments from MySQL
    private void loadPayments() {

        String sql = "SELECT payment_id, merchant_id, customer_upi, " +
                "amount_paise, status FROM merchant_payments";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                MerchantPayment payment = new MerchantPayment(
                        rs.getInt("payment_id"),
                        rs.getString("merchant_id"),
                        rs.getString("customer_upi"),
                        rs.getLong("amount_paise")
                );

                payment.setStatus(rs.getString("status"));
                payments.add(payment);
            }

        } catch (SQLException e) {
            throw new RuntimeException("Could not load merchant payments.", e);
        }
    }

    // Load settlements from MySQL
    private void loadSettlements() {

        String sql = "SELECT settlement_id, merchant_id, " +
                "total_amount_paise, mdr_paise, status FROM settlements";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                Settlement settlement = new Settlement(
                        rs.getInt("settlement_id"),
                        rs.getString("merchant_id"),
                        rs.getLong("total_amount_paise"),
                        rs.getLong("mdr_paise")
                );

                settlement.setStatus(rs.getString("status"));
                settlements.add(settlement);
            }

        } catch (SQLException e) {
            throw new RuntimeException("Could not load settlements.", e);
        }
    }
}
