package io.github.berkum.modernizer;

import io.github.berkum.modernizer.steps.map.Category;
import io.github.berkum.modernizer.steps.map.Entanglement;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * A small Swing application written into a temporary directory, with one case of every rule of the
 * analysis and the mapping. {@link #METHODS} states what the tool must find for each method: the
 * tests compare the tool's outputs with it and with {@link #FILES}.
 */
public final class FixtureApp {

    public static final String NAME = "fixture";
    public static final String LICENSE = "Apache-2.0";
    public static final String ATTRIBUTION = "Fixture application";
    public static final String EXCLUDE = "lib/**";
    public static final String DOMAIN_ORDERS = "orders";
    public static final String DOMAIN_DATA = "data";

    /** A source file of the fixture, and what its imports show. */
    public record SourceFile(String root, String path, String content, boolean excluded, boolean ui, boolean sql) {
        public long bytes() {
            return content.getBytes(StandardCharsets.UTF_8).length;
        }

        public long lines() {
            return content.lines().count();
        }
    }

    /** What the mapping must conclude about a method; {@code domain} and {@code entanglement} only for a rule. */
    public record Expected(Category category, String domain, Entanglement entanglement) {
        boolean rule() {
            return domain != null;
        }
    }

    public static final List<SourceFile> FILES = List.of(
        new SourceFile("src", "app/ui/Screen.java", """
            package app.ui;

            import app.domain.Order;
            import java.awt.event.ActionEvent;
            import java.awt.event.ActionListener;
            import java.sql.Connection;
            import java.sql.SQLException;
            import java.sql.Statement;
            import javax.swing.JButton;
            import javax.swing.JFrame;
            import javax.swing.JTextField;

            public class Screen extends JFrame {
                private final JTextField amount = new JTextField();
                private final JButton save = new JButton("Save");
                private Connection connection;

                void wire() {
                    save.addActionListener(new ActionListener() {
                        public void actionPerformed(ActionEvent e) {
                            double value = Double.parseDouble(amount.getText());
                            try (Statement st = connection.createStatement()) {
                                if (value > 100) {
                                    st.executeUpdate("UPDATE orders SET discount = 10");
                                }
                                st.executeUpdate("UPDATE orders SET total = " + (value * 0.9));
                            } catch (SQLException ex) {
                                throw new IllegalStateException("Cannot save the order", ex);
                            }
                        }
                    });
                }

                void refreshTitle() {
                    setTitle("Orders");
                }

                double totalOf(Order order) {
                    if (order.getQuantity() >= 10) {
                        return order.total() * 0.95;
                    }
                    return order.total();
                }

                void layoutFields() {
                    int width = getWidth() - 10;
                    if (width > 100) {
                        setSize(width, 50);
                    }
                }

                void toggle() {
                    if (save.isSelected()) {
                        amount.setEnabled(false);
                    }
                }
            }
            """, false, true, true),
        new SourceFile("src", "app/ui/Listener.java", """
            package app.ui;

            import app.domain.Order;
            import app.domain.OrderService;
            import java.awt.event.ActionEvent;
            import java.awt.event.ActionListener;

            public class Listener implements ActionListener {
                private final OrderService service = new OrderService();
                private final Order order = new Order();

                public void actionPerformed(ActionEvent e) {
                    service.confirm(order);
                }
            }
            """, false, true, false),
        new SourceFile("src", "app/ui/OrderTableModel.java", """
            package app.ui;

            import javax.swing.table.AbstractTableModel;

            public class OrderTableModel extends AbstractTableModel {
                public int getRowCount() {
                    return 1;
                }

                public int getColumnCount() {
                    return 2;
                }

                public Object getValueAt(int row, int col) {
                    return col == 0 ? "a" : "b";
                }
            }
            """, false, true, false),
        new SourceFile("src", "app/ui/Form.java", """
            package app.ui;

            import app.domain.Order;
            import java.io.FileWriter;
            import java.io.IOException;
            import java.sql.SQLException;
            import java.sql.Statement;
            import java.util.List;
            import javax.swing.JComboBox;
            import javax.swing.JLabel;
            import javax.swing.JPanel;
            import javax.swing.JTextField;

            public class Form extends JPanel {
                private JLabel[] labels;

                int count() {
                    return labels.length > 2 ? 1 : 0;
                }

                String status(Order o) {
                    return o.getQuantity() > 0 ? o.label() : "-";
                }

                int scan(List<Order> orders) {
                    int i = 0;
                    while (i < orders.size() && orders.get(i).getQuantity() > 0) {
                        i++;
                    }
                    return i;
                }

                void pick(JComboBox<String> box, Order o) {
                    switch (box.getSelectedIndex()) {
                        case 0:
                            o.confirm();
                            break;
                        default:
                            break;
                    }
                }

                void read(JTextField f) {
                    String v = "x";
                    v = f.getText();
                    int w;
                    w = f.getWidth();
                    if (v.isEmpty()) {
                        new Order().confirm();
                    }
                    if (w > 0) {
                        repaint();
                    }
                }

                void grow() {
                    int h = getHeight();
                    h += 10;
                    setSize(h, h);
                }

                boolean any(Order[] orders) {
                    if (orders.length > 0) {
                        orders[0].confirm();
                    }
                    return false;
                }

                void save(JTextField f, Statement st) throws SQLException, IOException {
                    if (f.getText().isEmpty()) {
                        st.execute("DELETE FROM orders");
                    }
                    if (f.getText().length() > 3) {
                        new FileWriter("x").close();
                    }
                }

                void later() {
                    Runnable r = new Runnable() {
                        public void run() {
                            refresh();
                        }
                    };
                    r.run();
                }

                void refresh() {
                    repaint();
                }
            }
            """, false, true, true),
        new SourceFile("src", "app/dao/Dao.java", """
            package app.dao;

            import java.sql.Connection;
            import java.sql.PreparedStatement;
            import java.sql.SQLException;
            import javax.sql.DataSource;

            public class Dao {
                private DataSource dataSource;

                public int countOrders(String customer) throws SQLException {
                    try (Connection c = dataSource.getConnection();
                         PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM orders WHERE customer = ?")) {
                        ps.setString(1, customer);
                        return ps.executeQuery().getInt(1);
                    }
                }

                public void close() throws SQLException {
                }
            }
            """, false, false, true),
        new SourceFile("src", "app/view/Chart.java", """
            package app.view;

            import app.domain.Order;

            public class Chart {
                double scale(Order order) {
                    return order.total() / 10;
                }
            }
            """, false, false, false),
        new SourceFile("src", "app/view/Labelled.java", """
            package app.view;

            public interface Labelled {
                String label();
            }
            """, false, false, false),
        new SourceFile("src", "lib/vendor/Library.java", """
            package lib.vendor;
            import javax.swing.JPanel;
            import java.sql.Statement;
            public class Library {}
            """, true, true, true),
        new SourceFile("more", "app/domain/Order.java", """
            package app.domain;

            import app.view.Labelled;
            import java.util.Comparator;

            /** Une commande. */
            public class Order implements Labelled {
                private int quantity;
                private double unitPrice;
                private Object customer;
                // é

                /** Total price of the order, with the {@code bulk} discount. Applies from 10 items. */
                public double total() {
                    double total = quantity * unitPrice;
                    if (quantity >= 10) {
                        total -= total * 0.05;
                    }
                    return total;
                }

                public void confirm() {
                    if (quantity <= 0) {
                        throw new IllegalArgumentException("An order needs at least one item");
                    }
                }

                public int getQuantity() {
                    return quantity;
                }

                public void attach(Object newCustomer) {
                    if (newCustomer == null || customer != null) {
                        return;
                    }
                    if (!(newCustomer == null)) {
                        customer = newCustomer;
                    }
                }

                public String label() {
                    return quantity > 1 ? "items" : "item";
                }

                public String category() {
                    switch (quantity) {
                        case 0: return "none";
                        case 1: return "single";
                        default: return "many";
                    }
                }

                public int sumUpTo(int n) {
                    int sum = 0;
                    for (int i = 0; i < n; i++) {
                        sum += i;
                    }
                    int k = 0;
                    do {
                        k++;
                    } while (k < n);
                    while (k > 0) {
                        k--;
                    }
                    return sum;
                }

                public Comparator<Order> byQuantity() {
                    return new Comparator<Order>() {
                        public int compare(Order a, Order b) {
                            return a.quantity - b.quantity;
                        }
                    };
                }

                @Override
                public String toString() {
                    return quantity > 0 ? "Order " + quantity : "Empty order";
                }
            }
            """, false, false, false),
        new SourceFile("more", "app/domain/OrderService.java", """
            package app.domain;

            import javax.swing.undo.UndoableEditSupport;

            public class OrderService {
                private final Notifier notifier = new Notifier();

                public void confirm(Order order) {
                    order.confirm();
                }

                public void process(Order order) {
                    if (order.total() > 0) {
                        notifier.notifyChanged();
                    }
                }

                public void record(UndoableEditSupport support, Order order) {
                    if (order.getQuantity() > 5) {
                        support.postEdit(null);
                    }
                }
            }
            """, false, true, false),
        new SourceFile("more", "app/domain/Notifier.java", """
            package app.domain;

            import javax.swing.JOptionPane;

            public class Notifier {
                public void notifyChanged() {
                    JOptionPane.showMessageDialog(null, "Changed");
                }
            }
            """, false, true, false),
        new SourceFile("more", "app/domain/Edge.java", """
            package app.domain;

            import java.util.List;

            public class Edge {
                enum Level { LOW, HIGH }

                record Range(int from, int to) {
                }

                @interface Marker {
                }

                abstract static class Shape {
                    abstract double area();
                }

                static <T> T first(List<T> list) {
                    return list.isEmpty() ? null : list.get(0);
                }

                void rethrow(RuntimeException e) {
                    throw e;
                }

                int local() {
                    class Counter {
                        int next(int x) {
                            return x + 1;
                        }
                    }
                    return new Counter().next(1);
                }

                boolean neg(boolean flag) {
                    if (!flag) {
                        return true;
                    }
                    return false;
                }

                boolean several(Order o) {
                    if (o != null && o.getQuantity() > 1) {
                        return true;
                    }
                    return false;
                }

                String name(String prefix, int n) {
                    return prefix + n + 'x';
                }

                void notYet() {
                    throw new UnsupportedOperationException("Not supported yet.");
                }

                int halt(int code) {
                    if (code > 50) {
                        System.exit(code);
                    }
                    return code;
                }

                long pause(long millis) throws InterruptedException {
                    if (millis > 100_000) {
                        Thread.sleep(millis);
                    }
                    return millis;
                }

                long stamp() {
                    return System.currentTimeMillis() + 1;
                }
            }
            """, false, false, false),
        new SourceFile("more", "app/domain/ReportWriter.java", """
            package app.domain;

            import java.io.FileWriter;
            import java.io.IOException;

            public class ReportWriter {
                public void export(String path) throws IOException {
                    try (FileWriter writer = new FileWriter(path)) {
                        writer.write("report");
                    }
                }
            }
            """, false, false, false));

    public static final List<String> ROOTS = List.of("src", "more");

    /** The classification of every method of the application's own code. */
    public static final Map<String, Expected> METHODS = Map.ofEntries(
        Map.entry("app.ui.Screen#wire()", new Expected(Category.UI, null, null)),
        Map.entry("app.ui.Screen$1#actionPerformed(java.awt.event.ActionEvent)",
            new Expected(Category.MIXED, "other", Entanglement.LISTENER)),
        Map.entry("app.ui.Screen#refreshTitle()", new Expected(Category.UI, null, null)),
        Map.entry("app.ui.Screen#totalOf(app.domain.Order)", new Expected(Category.MOVABLE, "other", Entanglement.INDIRECT)),
        Map.entry("app.ui.Screen#layoutFields()", new Expected(Category.UI, null, null)),
        Map.entry("app.ui.Screen#toggle()", new Expected(Category.UI, null, null)),
        Map.entry("app.ui.Listener#actionPerformed(java.awt.event.ActionEvent)", new Expected(Category.DELEGATING, null, null)),
        Map.entry("app.ui.OrderTableModel#getRowCount()", new Expected(Category.UI, null, null)),
        Map.entry("app.ui.OrderTableModel#getColumnCount()", new Expected(Category.UI, null, null)),
        Map.entry("app.ui.OrderTableModel#getValueAt(int,int)", new Expected(Category.UI, null, null)),
        Map.entry("app.dao.Dao#countOrders(java.lang.String)", new Expected(Category.DOMAIN, DOMAIN_DATA, Entanglement.NONE)),
        Map.entry("app.dao.Dao#close()", new Expected(Category.DOMAIN, null, null)),
        Map.entry("app.view.Chart#scale(app.domain.Order)", new Expected(Category.MOVABLE, "other", Entanglement.INDIRECT)),
        Map.entry("app.domain.Order#total()", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.domain.Order#confirm()", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.domain.Order#getQuantity()", new Expected(Category.DOMAIN, null, null)),
        Map.entry("app.domain.Order#attach(java.lang.Object)", new Expected(Category.DOMAIN, null, null)),
        Map.entry("app.domain.Order#label()", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.domain.Order#category()", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.domain.Order#sumUpTo(int)", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.domain.Order#byQuantity()", new Expected(Category.DOMAIN, null, null)),
        Map.entry("app.domain.Order#toString()", new Expected(Category.DOMAIN, null, null)),
        Map.entry("app.domain.Order$1#compare(app.domain.Order,app.domain.Order)",
            new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.domain.OrderService#confirm(app.domain.Order)", new Expected(Category.DOMAIN, null, null)),
        Map.entry("app.domain.OrderService#process(app.domain.Order)", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.INDIRECT)),
        Map.entry("app.domain.OrderService#record(javax.swing.undo.UndoableEditSupport,app.domain.Order)",
            new Expected(Category.MIXED, DOMAIN_ORDERS, Entanglement.DIRECT)),
        Map.entry("app.domain.Notifier#notifyChanged()", new Expected(Category.UI, null, null)),
        Map.entry("app.domain.ReportWriter#export(java.lang.String)", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.ui.Form#count()", new Expected(Category.UI, null, null)),
        Map.entry("app.ui.Form#status(app.domain.Order)", new Expected(Category.MOVABLE, "other", Entanglement.INDIRECT)),
        Map.entry("app.ui.Form#scan(java.util.List)", new Expected(Category.DELEGATING, null, null)),
        Map.entry("app.ui.Form#pick(javax.swing.JComboBox,app.domain.Order)", new Expected(Category.MIXED, "other", Entanglement.DIRECT)),
        Map.entry("app.ui.Form#read(javax.swing.JTextField)", new Expected(Category.MIXED, "other", Entanglement.DIRECT)),
        Map.entry("app.ui.Form#grow()", new Expected(Category.UI, null, null)),
        Map.entry("app.ui.Form#any(app.domain.Order[])", new Expected(Category.MOVABLE, "other", Entanglement.INDIRECT)),
        Map.entry("app.ui.Form#save(javax.swing.JTextField,java.sql.Statement)", new Expected(Category.MIXED, "other", Entanglement.DIRECT)),
        Map.entry("app.ui.Form$1#run()", new Expected(Category.UI, null, null)),
        Map.entry("app.ui.Form#later()", new Expected(Category.UI, null, null)),
        Map.entry("app.ui.Form#refresh()", new Expected(Category.UI, null, null)),
        Map.entry("app.domain.Edge#first(java.util.List)", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.domain.Edge#rethrow(java.lang.RuntimeException)", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.domain.Edge#local()", new Expected(Category.DOMAIN, null, null)),
        Map.entry("app.domain.Edge$1Counter#next(int)", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.domain.Edge#neg(boolean)", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.domain.Edge#several(app.domain.Order)", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.domain.Edge#name(java.lang.String,int)", new Expected(Category.DOMAIN, null, null)),
        Map.entry("app.domain.Edge#notYet()", new Expected(Category.DOMAIN, null, null)),
        Map.entry("app.domain.Edge#halt(int)", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.domain.Edge#pause(long)", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)),
        Map.entry("app.domain.Edge#stamp()", new Expected(Category.DOMAIN, DOMAIN_ORDERS, Entanglement.NONE)));

    private final Path dir;

    private FixtureApp(Path dir) {
        this.dir = dir;
    }

    public static FixtureApp create(Path parent) {
        Path dir = parent.resolve("app");
        try {
            for (SourceFile file : FILES) {
                Path target = dir.resolve(file.root()).resolve(file.path());
                Files.createDirectories(target.getParent());
                Files.writeString(target, file.content(), StandardCharsets.UTF_8);
            }
            Files.createDirectories(dir.resolve("src/resources"));
            Files.writeString(dir.resolve("src/resources/notes.txt"), "not Java");
            // A view loaded by name from a configuration file: extraction must take it along
            Files.writeString(dir.resolve("src/resources/views.xml"), "<views><view class=\"app.ui.Form\"/></views>");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        FixtureApp app = new FixtureApp(dir);
        app.writeConfig(defaultConfig());
        return app;
    }

    public static String defaultConfig() {
        return """
            name: %s
            sourceRoots: [%s]
            excludes: ["%s"]
            license:
              spdx: %s
              attribution: %s
            analysis:
              uiApplicationPackages: ["app.view.**"]
            domains:
              - name: %s
                priority: true
                packages: ["app.domain.**"]
              - name: %s
                packages: ["app.dao.**"]
            """.formatted(NAME, String.join(", ", ROOTS), EXCLUDE, LICENSE, ATTRIBUTION, DOMAIN_ORDERS, DOMAIN_DATA);
    }

    /** The same application with the optional AI assistance turned on. */
    public static String aiEnabledConfig() {
        return defaultConfig() + "ai:\n  enabled: true\n";
    }

    public Path dir() {
        return dir;
    }

    public Path config() {
        return dir.resolve("modernize.yaml");
    }

    public void writeConfig(String yaml) {
        try {
            Files.writeString(config(), yaml);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Path source(SourceFile file) {
        return dir.resolve(file.root()).resolve(file.path());
    }

    /** Changes a source file, which changes the fingerprint of the analysis. */
    public void editSource(SourceFile file, String content) {
        try {
            Files.writeString(source(file), content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static List<SourceFile> applicationFiles() {
        return FILES.stream().filter(f -> !f.excluded()).toList();
    }

    public static List<SourceFile> excludedFiles() {
        return FILES.stream().filter(SourceFile::excluded).toList();
    }

    /** Method ids of the expected rules. */
    public static List<String> ruleMethods() {
        return METHODS.entrySet().stream().filter(e -> e.getValue().rule()).map(Map.Entry::getKey).sorted().toList();
    }

    public static Map<Category, Long> perCategory() {
        return METHODS.values().stream().collect(Collectors.groupingBy(Expected::category, Collectors.counting()));
    }
}
