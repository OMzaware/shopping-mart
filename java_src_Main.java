// Simple Java Swing client that talks to the Flask server.
// Requires gson library on the classpath (e.g., gson-2.8.9.jar)
//
// Compile:
// javac -cp "java/lib/gson-2.8.9.jar" -d java/bin java/src/Main.java
// Run:
// java -cp "java/bin:java/lib/gson-2.8.9.jar" Main

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.lang.reflect.Type;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;

public class Main {
    static final String SERVER = "http://127.0.0.1:5000";

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new LoginFrame();
        });
    }

    static class ApiClient {
        private final Gson gson = new Gson();

        private String postJson(String endpoint, String jsonPayload) throws IOException {
            URL url = new URL(SERVER + endpoint);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(jsonPayload.getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                return sb.toString();
            }
        }

        private String get(String endpoint) throws IOException {
            URL url = new URL(SERVER + endpoint);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                return sb.toString();
            }
        }

        public Map<String, Object> login(String username, String password, String role) throws IOException {
            Map<String, Object> payload = new HashMap<>();
            payload.put("username", username);
            payload.put("password", password);
            payload.put("role", role);
            String resp = postJson("/login", gson.toJson(payload));
            Type t = new TypeToken<Map<String, Object>>(){}.getType();
            return gson.fromJson(resp, t);
        }

        public List<Map<String, Object>> getProducts() throws IOException {
            String resp = get("/products");
            Map<String, Object> m = gson.fromJson(resp, Map.class);
            Object p = m.get("products");
            Type listType = new TypeToken<List<Map<String, Object>>>(){}.getType();
            return gson.fromJson(gson.toJson(p), listType);
        }

        public Map<String, Object> addProduct(String name, double price, int stock, File imageFile) throws IOException {
            if (imageFile == null) {
                Map<String, Object> payload = new HashMap<>();
                payload.put("name", name);
                payload.put("price", price);
                payload.put("stock", stock);
                String resp = postJson("/products", gson.toJson(payload));
                Type t = new TypeToken<Map<String, Object>>(){}.getType();
                return gson.fromJson(resp, t);
            }

            String boundary = "----WebKitFormBoundary" + Long.toHexString(System.currentTimeMillis());
            URL url = new URL(SERVER + "/products");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setDoOutput(true);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

            try (OutputStream out = conn.getOutputStream();
                 PrintWriter writer = new PrintWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8), true)) {

                writer.append("--").append(boundary).append("\r\n");
                writer.append("Content-Disposition: form-data; name=\"name\"").append("\r\n\r\n");
                writer.append(name).append("\r\n");

                writer.append("--").append(boundary).append("\r\n");
                writer.append("Content-Disposition: form-data; name=\"price\"").append("\r\n\r\n");
                writer.append(String.valueOf(price)).append("\r\n");

                writer.append("--").append(boundary).append("\r\n");
                writer.append("Content-Disposition: form-data; name=\"stock\"").append("\r\n\r\n");
                writer.append(String.valueOf(stock)).append("\r\n");

                String fileName = imageFile.getName();
                String mimeType = Files.probeContentType(imageFile.toPath());
                if (mimeType == null) mimeType = "application/octet-stream";

                writer.append("--").append(boundary).append("\r\n");
                writer.append("Content-Disposition: form-data; name=\"image\"; filename=\"").append(fileName).append("\"\r\n");
                writer.append("Content-Type: ").append(mimeType).append("\r\n\r\n");
                writer.flush();

                try (FileInputStream inputStream = new FileInputStream(imageFile)) {
                    byte[] buffer = new byte[4096];
                    int bytesRead;
                    while ((bytesRead = inputStream.read(buffer)) != -1) {
                        out.write(buffer, 0, bytesRead);
                    }
                    out.flush();
                }
                writer.append("\r\n");
                writer.append("--").append(boundary).append("--").append("\r\n");
                writer.flush();
            }

            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                Type t = new TypeToken<Map<String, Object>>(){}.getType();
                return gson.fromJson(sb.toString(), t);
            }
        }

        public Map<String, Object> createBill(List<Map<String, Object>> items) throws IOException {
            Map<String, Object> payload = new HashMap<>();
            payload.put("items", items);
            String resp = postJson("/bill", gson.toJson(payload));
            Type t = new TypeToken<Map<String, Object>>(){}.getType();
            return gson.fromJson(resp, t);
        }
    }

    static class LoginFrame extends JFrame {
        JTextField usernameField;
        JPasswordField passwordField;
        JComboBox<String> roleBox;
        ApiClient api = new ApiClient();

        LoginFrame() {
            setTitle("Shopping Mart - Login");
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            setSize(360, 220);
            setLocationRelativeTo(null);
            JPanel p = new JPanel(new BorderLayout());
            p.setBorder(new EmptyBorder(10, 10, 10, 10));
            JPanel form = new JPanel(new GridLayout(4, 2, 8, 8));
            form.add(new JLabel("Username:"));
            usernameField = new JTextField("customer");
            form.add(usernameField);
            form.add(new JLabel("Password:"));
            passwordField = new JPasswordField("customerpass");
            form.add(passwordField);
            form.add(new JLabel("Role:"));
            roleBox = new JComboBox<>(new String[]{"customer", "cashier"});
            form.add(roleBox);
            p.add(form, BorderLayout.CENTER);

            JButton loginBtn = new JButton("Login");
            loginBtn.addActionListener(e -> doLogin());
            p.add(loginBtn, BorderLayout.SOUTH);

            add(p);
            setVisible(true);
        }

        private void doLogin() {
            String u = usernameField.getText().trim();
            String pw = new String(passwordField.getPassword());
            String role = (String) roleBox.getSelectedItem();
            try {
                Map<String, Object> resp = api.login(u, pw, role);
                Double ok = (Double) resp.getOrDefault("ok", 0.0);
                if (ok.intValue() == 1) {
                    this.dispose();
                    if ("customer".equals(role)) {
                        SwingUtilities.invokeLater(() -> new CustomerFrame(api, u));
                    } else {
                        SwingUtilities.invokeLater(() -> new CashierFrame(api, u));
                    }
                } else {
                    JOptionPane.showMessageDialog(this, "Login failed: " + resp.get("message"));
                }
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Server error: " + ex.getMessage());
            }
        }
    }

    static class CustomerFrame extends JFrame {
        ApiClient api;
        String username;
        java.util.List<Map<String, Object>> products = new ArrayList<>();
        Map<Integer, Integer> cart = new HashMap<>();
        JPanel listPanel;

        CustomerFrame(ApiClient api, String username) {
            this.api = api;
            this.username = username;
            setTitle("Shopping Mart - Customer (" + username + ")");
            setSize(700, 500);
            setLocationRelativeTo(null);
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

            JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
            JButton refreshBtn = new JButton("Refresh Products");
            refreshBtn.addActionListener(e -> loadProducts());
            top.add(refreshBtn);
            JButton viewCartBtn = new JButton("View Cart / Checkout");
            viewCartBtn.addActionListener(e -> showCart());
            top.add(viewCartBtn);
            add(top, BorderLayout.NORTH);

            listPanel = new JPanel();
            listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
            JScrollPane scroll = new JScrollPane(listPanel);
            add(scroll, BorderLayout.CENTER);

            loadProducts();
            setVisible(true);
        }

        private void loadProducts() {
            listPanel.removeAll();
            try {
                products = api.getProducts();
                for (Map<String, Object> p : products) {
                    int id = ((Number)p.get("id")).intValue();
                    String name = (String) p.get("name");
                    double price = ((Number)p.get("price")).doubleValue();
                    int stock = ((Number)p.get("stock")).intValue();
                    String imageUrl = p.get("image_url") == null ? null : p.get("image_url").toString();

                    JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT));
                    if (imageUrl != null && !imageUrl.isEmpty()) {
                        try {
                            BufferedImage img = ImageIO.read(new URL(imageUrl));
                            if (img != null) {
                                Image scaled = img.getScaledInstance(64, 64, Image.SCALE_SMOOTH);
                                JLabel imgLabel = new JLabel(new ImageIcon(scaled));
                                row.add(imgLabel);
                            } else {
                                row.add(new JLabel("[no image]"));
                            }
                        } catch (Exception ex) {
                            row.add(new JLabel("[img load failed]"));
                        }
                    } else {
                        row.add(new JLabel("[no image]"));
                    }

                    row.add(new JLabel(String.format("  %d - %s - $%.2f - stock: %d", id, name, price, stock)));
                    SpinnerNumberModel spinModel = new SpinnerNumberModel(0, 0, stock, 1);
                    JSpinner qtySpinner = new JSpinner(spinModel);
                    row.add(new JLabel("Qty:"));
                    row.add(qtySpinner);
                    JButton addBtn = new JButton("Add to Cart");
                    addBtn.addActionListener(e -> {
                        int q = (Integer) qtySpinner.getValue();
                        if (q > 0) {
                            cart.put(id, cart.getOrDefault(id, 0) + q);
                            JOptionPane.showMessageDialog(this, "Added to cart");
                        }
                    });
                    row.add(addBtn);
                    listPanel.add(row);
                }
                listPanel.revalidate();
                listPanel.repaint();
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Failed to load products: " + ex.getMessage());
            }
        }

        private void showCart() {
            if (cart.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Cart is empty.");
                return;
            }
            List<Map<String, Object>> items = new ArrayList<>();
            for (Map.Entry<Integer, Integer> e : cart.entrySet()) {
                Map<String, Object> it = new HashMap<>();
                it.put("product_id", e.getKey());
                it.put("qty", e.getValue());
                items.add(it);
            }
            try {
                Map<String, Object> resp = api.createBill(items);
                Double ok = (Double) resp.getOrDefault("ok", 0.0);
                if (ok.intValue() == 1) {
                    Map<String, Object> bill = (Map<String, Object>) resp.get("bill");
                    new BillFrame(bill);
                    cart.clear();
                } else {
                    JOptionPane.showMessageDialog(this, "Failed to create bill: " + resp.get("message"));
                }
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage());
            }
        }
    }

    static class CashierFrame extends JFrame {
        ApiClient api;
        String username;
        JPanel listPanel;
        java.util.List<Map<String, Object>> products = new ArrayList<>();
        File selectedImageFile = null;
        JLabel chosenFileLabel = new JLabel("No image chosen");

        CashierFrame(ApiClient api, String username) {
            this.api = api;
            this.username = username;
            setTitle("Shopping Mart - Cashier (" + username + ")");
            setSize(800, 600);
            setLocationRelativeTo(null);
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

            JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
            JButton refreshBtn = new JButton("Refresh Products");
            refreshBtn.addActionListener(e -> loadProducts());
            top.add(refreshBtn);
            add(top, BorderLayout.NORTH);

            listPanel = new JPanel();
            listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
            JScrollPane scroll = new JScrollPane(listPanel);
            add(scroll, BorderLayout.CENTER);

            JPanel addPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
            JTextField nameField = new JTextField(12);
            JTextField priceField = new JTextField(6);
            JTextField stockField = new JTextField(4);
            JButton chooseImageBtn = new JButton("Choose Image");
            chooseImageBtn.addActionListener(e -> {
                JFileChooser chooser = new JFileChooser();
                int res = chooser.showOpenDialog(this);
                if (res == JFileChooser.APPROVE_OPTION) {
                    selectedImageFile = chooser.getSelectedFile();
                    chosenFileLabel.setText(selectedImageFile.getName());
                }
            });
            JButton addBtn = new JButton("Add Product");
            addBtn.addActionListener(e -> {
                String n = nameField.getText().trim();
                double p = 0.0;
                int s = 0;
                try {
                    p = Double.parseDouble(priceField.getText().trim());
                    s = Integer.parseInt(stockField.getText().trim());
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(this, "Invalid price or stock");
                    return;
                }
                try {
                    Map<String, Object> r = api.addProduct(n, p, s, selectedImageFile);
                    Double ok = (Double) r.getOrDefault("ok", 0.0);
                    if (ok.intValue() == 1) {
                        JOptionPane.showMessageDialog(this, "Product added");
                        nameField.setText("");
                        priceField.setText("");
                        stockField.setText("");
                        selectedImageFile = null;
                        chosenFileLabel.setText("No image chosen");
                        loadProducts();
                    } else {
                        JOptionPane.showMessageDialog(this, "Add failed: " + r.get("message"));
                    }
                } catch (IOException ex) {
                    JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage());
                }
            });
            addPanel.add(new JLabel("Name:"));
            addPanel.add(nameField);
            addPanel.add(new JLabel("Price:"));
            addPanel.add(priceField);
            addPanel.add(new JLabel("Stock:"));
            addPanel.add(stockField);
            addPanel.add(chooseImageBtn);
            addPanel.add(chosenFileLabel);
            addPanel.add(addBtn);
            add(addPanel, BorderLayout.SOUTH);

            loadProducts();
            setVisible(true);
        }

        private void loadProducts() {
            listPanel.removeAll();
            try {
                products = api.getProducts();
                for (Map<String, Object> p : products) {
                    int id = ((Number)p.get("id")).intValue();
                    String name = (String) p.get("name");
                    double price = ((Number)p.get("price")).doubleValue();
                    int stock = ((Number)p.get("stock")).intValue();
                    String imageUrl = p.get("image_url") == null ? null : p.get("image_url").toString();

                    JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT));
                    if (imageUrl != null && !imageUrl.isEmpty()) {
                        try {
                            BufferedImage img = ImageIO.read(new URL(imageUrl));
                            if (img != null) {
                                Image scaled = img.getScaledInstance(64, 64, Image.SCALE_SMOOTH);
                                JLabel imgLabel = new JLabel(new ImageIcon(scaled));
                                row.add(imgLabel);
                            } else {
                                row.add(new JLabel("[no image]"));
                            }
                        } catch (Exception ex) {
                            row.add(new JLabel("[img load failed]"));
                        }
                    } else {
                        row.add(new JLabel("[no image]"));
                    }
                    row.add(new JLabel(String.format("  %d - %s - $%.2f - stock: %d", id, name, price, stock)));
                    listPanel.add(row);
                }
                listPanel.revalidate();
                listPanel.repaint();
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Failed to load products: " + ex.getMessage());
            }
        }
    }

    static class BillFrame extends JFrame {
        BillFrame(Map<String, Object> bill) {
            setTitle("Bill");
            setSize(400, 500);
            setLocationRelativeTo(null);
            setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            JPanel p = new JPanel();
            p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
            p.setBorder(new EmptyBorder(10, 10, 10, 10));
            java.util.List<Map<String, Object>> lines = (List<Map<String, Object>>) bill.get("lines");
            p.add(new JLabel("Items:"));
            for (Map<String, Object> ln : lines) {
                String name = (String) ln.get("name");
                double price = ((Number)ln.get("price")).doubleValue();
                int qty = ((Number)ln.get("qty")).intValue();
                double lt = ((Number)ln.get("line_total")).doubleValue();
                p.add(new JLabel(String.format("%s x%d @ $%.2f = $%.2f", name, qty, price, lt)));
            }
            p.add(Box.createRigidArea(new Dimension(0,10)));
            double subtotal = ((Number)bill.get("subtotal")).doubleValue();
            double tax = ((Number)bill.get("tax")).doubleValue();
            double total = ((Number)bill.get("total")).doubleValue();
            p.add(new JLabel(String.format("Subtotal: $%.2f", subtotal)));
            p.add(new JLabel(String.format("Tax (5%%): $%.2f", tax)));
            p.add(new JLabel(String.format("Total: $%.2f", total)));
            p.add(Box.createRigidArea(new Dimension(0,10)));
            p.add(new JLabel("Payment options:"));
            List<String> opts = (List<String>) bill.get("payment_options");
            for (String o : opts) p.add(new JLabel("- " + o));
            add(p);
            setVisible(true);
        }
    }
}