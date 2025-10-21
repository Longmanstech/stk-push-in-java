import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.json.JSONException;

public class MegaPaySTKPush extends JFrame {
    private JTextField apiKeyField;
    private JTextField emailField;
    private JTextField amountField;
    private JTextField phoneField;
    private JTextField referenceField;
    private JTextArea logArea;
    private JButton submitButton;
    private JButton clearButton;
    
    // Your credentials (pre-filled for convenience)
    private static final String DEFAULT_API_KEY = "";
    private static final String DEFAULT_EMAIL = "";
    private static final String DEFAULT_REFERENCE = "";
    
    public MegaPaySTKPush() {
        initializeUI();
    }
    
    private void initializeUI() {
        setTitle("MegaPay STK Push - Java GUI");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));
        
        // Create main panel
        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        // Form panel
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createTitledBorder("Payment Details"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(5, 5, 5, 5);
        
        // API Key
        gbc.gridx = 0; gbc.gridy = 0;
        formPanel.add(new JLabel("API Key:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1.0;
        apiKeyField = new JTextField(DEFAULT_API_KEY, 20);
        formPanel.add(apiKeyField, gbc);
        
        // Email
        gbc.gridx = 0; gbc.gridy = 1;
        formPanel.add(new JLabel("Email:"), gbc);
        gbc.gridx = 1;
        emailField = new JTextField(DEFAULT_EMAIL, 20);
        formPanel.add(emailField, gbc);
        
        // Amount
        gbc.gridx = 0; gbc.gridy = 2;
        formPanel.add(new JLabel("Amount:"), gbc);
        gbc.gridx = 1;
        amountField = new JTextField(20);
        formPanel.add(amountField, gbc);
        
        // Phone Number
        gbc.gridx = 0; gbc.gridy = 3;
        formPanel.add(new JLabel("Phone Number:"), gbc);
        gbc.gridx = 1;
        phoneField = new JTextField("0768681450", 20);
        formPanel.add(phoneField, gbc);
        
        // Reference
        gbc.gridx = 0; gbc.gridy = 4;
        formPanel.add(new JLabel("Reference:"), gbc);
        gbc.gridx = 1;
        referenceField = new JTextField(DEFAULT_REFERENCE, 20);
        formPanel.add(referenceField, gbc);
        
        // Buttons panel
        JPanel buttonPanel = new JPanel(new FlowLayout());
        submitButton = new JButton("Send STK Push");
        clearButton = new JButton("Clear");
        buttonPanel.add(submitButton);
        buttonPanel.add(clearButton);
        
        // Log area
        logArea = new JTextArea(10, 50);
        logArea.setEditable(false);
        JScrollPane scrollPane = new JScrollPane(logArea);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Transaction Log"));
        
        // Add components to main panel
        mainPanel.add(formPanel, BorderLayout.NORTH);
        mainPanel.add(buttonPanel, BorderLayout.CENTER);
        
        add(mainPanel, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);
        
        // Add event listeners
        submitButton.addActionListener(new SubmitButtonListener());
        clearButton.addActionListener(e -> clearForm());
        
        pack();
        setLocationRelativeTo(null); // Center the window
        setSize(600, 500);
    }
    
    private class SubmitButtonListener implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            submitPayment();
        }
    }
    
    private void submitPayment() {
        // Get values from form
        String apiKey = apiKeyField.getText().trim();
        String email = emailField.getText().trim();
        String amountStr = amountField.getText().trim();
        String phone = phoneField.getText().trim();
        String reference = referenceField.getText().trim();
        
        // Validate inputs
        if (apiKey.isEmpty() || email.isEmpty() || amountStr.isEmpty() || phone.isEmpty()) {
            log("Please fill in all required fields");
            return;
        }
        
        try {
            double amount = Double.parseDouble(amountStr);
            if (amount <= 0) {
                log("Amount must be greater than 0");
                return;
            }
        } catch (NumberFormatException e) {
            log("Invalid amount format");
            return;
        }
        
        // Format phone number (remove any non-digit characters)
        String formattedPhone = formatPhoneNumber(phone);
        if (formattedPhone == null) {
            log("Invalid phone number format");
            return;
        }
        
        // Disable submit button during processing
        submitButton.setEnabled(false);
        
        // Execute payment in background thread
        SwingWorker<String, Void> worker = new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return makePayment(apiKey, email, amountStr, formattedPhone, reference);
            }
            
            @Override
            protected void done() {
                try {
                    String transactionId = get();
                    if (transactionId != null) {
                        log("STK Push sent successfully!");
                        log("Transaction ID: " + transactionId);
                        log("Waiting for user to enter MPESA PIN...");
                        
                        // Schedule payment verification after 25 seconds
                        schedulePaymentVerification(apiKey, email, transactionId);
                    }
                } catch (Exception ex) {
                    log("❌ Error: " + ex.getMessage());
                } finally {
                    submitButton.setEnabled(true);
                }
            }
        };
        
        worker.execute();
    }
    
    private String formatPhoneNumber(String phone) {
        // Remove all non-digit characters
        String digitsOnly = phone.replaceAll("[^0-9]", "");
        
        // Kenyan phone number validation and formatting
        if (digitsOnly.startsWith("254") && digitsOnly.length() == 12) {
            return digitsOnly;
        } else if (digitsOnly.startsWith("07") && digitsOnly.length() == 10) {
            return "254" + digitsOnly.substring(1);
        } else if (digitsOnly.startsWith("7") && digitsOnly.length() == 9) {
            return "254" + digitsOnly;
        } else if (digitsOnly.startsWith("01") && digitsOnly.length() == 10) {
            return "254" + digitsOnly.substring(1);
        }
        
        return null; // Invalid format
    }
    
    private String makePayment(String apiKey, String email, String amount, String msisdn, String reference) {
        try {
            URL url = new URL("https://megapay.co.ke/backend/v1/initiatestk");
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setDoOutput(true);
            
            // Create JSON payload
            JSONObject payload = new JSONObject();
            payload.put("api_key", apiKey);
            payload.put("email", email);
            payload.put("amount", amount);
            payload.put("msisdn", msisdn);
            payload.put("reference", reference);
            
            log("Sending STK Push request...");
            log("Phone: " + msisdn);
            log("Amount: " + amount);
            
            // Send request
            try (OutputStream os = connection.getOutputStream()) {
                byte[] input = payload.toString().getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }
            
            // Get response
            int responseCode = connection.getResponseCode();
            String responseBody = new String(connection.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            
            log("Response Code: " + responseCode);
            log("Response Body: " + responseBody);
            
            JSONObject result = new JSONObject(responseBody);
            
            // Extract transaction_request_id
            if (result.has("transaction_request_id")) {
                return result.getString("transaction_request_id");
            } else {
                log("Transaction Request ID not found in response");
                return null;
            }
            
        } catch (IOException | JSONException e) {
            log("Error making payment: " + e.getMessage());
            return null;
        }
    }
    
    private void verifyPayment(String apiKey, String email, String transactionRequestId) {
        if (transactionRequestId == null) {
            log("Cannot verify payment — missing transaction_request_id.");
            return;
        }
        
        try {
            URL url = new URL("https://megapay.co.ke/backend/v1/transactionstatus");
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setDoOutput(true);
            
            JSONObject payload = new JSONObject();
            payload.put("api_key", apiKey);
            payload.put("email", email);
            payload.put("transaction_request_id", transactionRequestId);
            
            log("🔍 Verifying payment...");
            
            try (OutputStream os = connection.getOutputStream()) {
                byte[] input = payload.toString().getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }
            
            int responseCode = connection.getResponseCode();
            String responseBody = new String(connection.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            
            log("📥 Verification Response Code: " + responseCode);
            log("📥 Verification Response: " + responseBody);
            
        } catch (IOException | JSONException e) {
            log("❌ Error verifying payment: " + e.getMessage());
        }
    }
    
    private void schedulePaymentVerification(String apiKey, String email, String transactionId) {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.schedule(() -> {
            SwingUtilities.invokeLater(() -> {
                log("⏰ Verifying payment after 25 seconds...");
                verifyPayment(apiKey, email, transactionId);
            });
        }, 25, TimeUnit.SECONDS);
        
        scheduler.shutdown();
    }
    
    private void log(String message) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }
    
    private void clearForm() {
        amountField.setText("");
        phoneField.setText("");
        logArea.setText("");
    }
    
    public static void main(String[] args) {
        // Set system look and feel
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeel());
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        SwingUtilities.invokeLater(() -> {
            new MegaPaySTKPush().setVisible(true);
        });
    }
}