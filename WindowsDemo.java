import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.sql.*;
import java.util.Arrays;
import java.util.concurrent.*;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Desktop rehearsal using only the application's demo accounts and an isolated home. */
public class WindowsDemo {
    static JFrame frame;
    static Path evidence;
    static Stream<Component> walk(Component c) {
        return Stream.concat(Stream.of(c), c instanceof Container p
                ? Arrays.stream(p.getComponents()).flatMap(WindowsDemo::walk) : Stream.empty());
    }
    static <T> Stream<T> visible(Component c, Class<T> type) {
        return walk(c).filter(Component::isShowing).filter(type::isInstance).map(type::cast);
    }
    static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        System.out.println("PASS " + message);
    }
    static <T> T ui(Callable<T> task) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) return task.call();
        FutureTask<T> future = new FutureTask<>(task);
        SwingUtilities.invokeLater(future);
        return future.get(15, TimeUnit.SECONDS);
    }
    static <T> T await(String name, Callable<T> read) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(18);
        do {
            T value = ui(read);
            if (value != null) return value;
            Thread.sleep(100);
        } while (System.nanoTime() < deadline);
        throw new AssertionError("Waiting for " + name + ", visible dialogs " +
            ui(() -> Arrays.stream(Window.getWindows()).filter(Window::isShowing)
                .filter(JDialog.class::isInstance).map(w -> ((JDialog)w).getTitle()).toList()));
    }
    static JDialog dialog(String title) throws Exception {
        return await(title, () -> Arrays.stream(Window.getWindows()).filter(Window::isShowing)
            .filter(JDialog.class::isInstance).map(JDialog.class::cast)
            .filter(d -> title.equals(d.getTitle())).findFirst().orElse(null));
    }
    static void click(Component root, String text) throws Exception {
        AbstractButton button = await(text, () -> visible(root, AbstractButton.class)
            .filter(b -> text.equals(b.getText()) && b.isEnabled()).findFirst().orElse(null));
        SwingUtilities.invokeLater(() -> button.doClick(0));
    }
    static void capture(Window window, String name) throws Exception {
        ui(() -> {
            window.validate();
            BufferedImage image = new BufferedImage(window.getWidth(), window.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            try { window.printAll(g); } finally { g.dispose(); }
            ImageIO.write(image, "png", evidence.resolve(name + ".png").toFile());
            return null;
        });
    }
    static int scalar(String sql) throws Exception {
        Path file = Path.of(System.getProperty("user.home"), ".flight-reservation-system", "flightres.db");
        if (!Files.isRegularFile(file)) throw new AssertionError("Missing isolated SQLite database");
        try (Connection db = DriverManager.getConnection("jdbc:sqlite:" + file);
             Statement st = db.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            if (!rs.next()) throw new AssertionError("No result");
            return rs.getInt(1);
        }
    }
    static void login(String user, String password, boolean notice) throws Exception {
        JTextField name = await("login", () -> visible(frame, JTextField.class)
            .filter(f -> !(f instanceof JPasswordField)).findFirst().orElse(null));
        ui(() -> {
            name.setText(user);
            visible(frame,JPasswordField.class).findFirst().orElseThrow().setText(password);
            return null;
        });
        click(frame,"Sign In");
        if (notice) click(dialog("This Month's Promotion"), "OK");
        JTabbedPane tabs = await("dashboard", () -> visible(frame,JTabbedPane.class).findFirst().orElse(null));
        ui(() -> {
            for (int i=0;i<tabs.getTabCount();i++) {
                tabs.setSelectedIndex(i);
                frame.validate();
                for (JTable t : visible(frame,JTable.class).toList()) {
                    if (!(t instanceof frs.presentation.common.FlightTable)) continue;
                    t.doLayout();
                    int available=t.getParent().getWidth();
                    System.out.println("Layout "+tabs.getTitleAt(i)+" "+t.getPreferredSize().width+"/"+available+" rows="+t.getRowCount());
                    check(t.getPreferredSize().width<=available,"default viewport fits");
                    for(int c=0;c<t.getColumnCount();c++) {
                        var h=t.getTableHeader().getDefaultRenderer().getTableCellRendererComponent(t,t.getColumnName(c),false,false,-1,c);
                        check(h.getPreferredSize().width<=t.getColumnModel().getColumn(c).getWidth(),"header fits");
                        for(int r=0;r<t.getRowCount();r++) {
                            var d=t.prepareRenderer(t.getCellRenderer(r,c),r,c).getPreferredSize();
                            var b=t.getCellRect(r,c,false);
                            check(d.width<=b.width && d.height<=b.height,"cell fits "+t.getColumnName(c));
                        }
                    }
                    capture(frame,user+"-tab"+i);
                }
                System.out.println(user + " opened " + tabs.getTitleAt(i));
            }
            tabs.setSelectedIndex(0);
            return null;
        });
        capture(frame, user);
    }
    static void select(String value) throws Exception {
        await("row " + value, () -> {
            JTable table = visible(frame,JTable.class).findFirst().orElse(null);
            if (table != null) for(int row=0;row<table.getRowCount();row++)
                for(int col=0;col<table.getColumnCount();col++)
                    if(value.equals(table.getValueAt(row,col))) {
                        table.setRowSelectionInterval(row,row);
                        return true;
                    }
            return null;
        });
    }
    static final String ticket = " FROM reservations r JOIN flights f ON f.id=r.flight_id WHERE f.flight_number='SB150'";
    static void book() throws Exception {
        check(scalar("SELECT COUNT(*) FROM monthly_promotions WHERE shown_at IS NULL")==1,"offer drawn before login");
        login("admin","admin123",false); click(frame,"Logout");
        login("agent1","agent123",false); click(frame,"Logout");
        login("cust1","cust123",true);
        check(scalar("SELECT COUNT(*) FROM monthly_promotions WHERE shown_at IS NOT NULL")==1,"customer notice recorded");
        select("SB150"); click(frame,"Book Selected Flight");
        JDialog seats=dialog("Select a Seat");
        click(seats,"12A"); click(seats,"Confirm");
        click(dialog("Review Your Booking"),"Continue to payment");
        JDialog pay=dialog("Payment");
        ui(() -> {
            var fields=visible(pay,JTextField.class).toList();
            fields.get(0).setText("Demo Passenger");
            fields.get(1).setText("4111111111111111");
            fields.get(2).setText("123");
            visible(pay,JComboBox.class).filter(b -> b.getItemCount()==11).findFirst().orElseThrow().setSelectedIndex(2);
            return null;
        });
        click(pay,"Pay");
        JDialog confirmation=dialog("Booking Confirmed");
        capture(confirmation,"confirmation"); click(confirmation,"Close");
        check(scalar("SELECT COUNT(*)"+ticket+" AND r.status='CONFIRMED' AND r.seat_label='12A'")==1,"paid booking saved");
        reservations(); select("12A (ECONOMY)"); click(frame,"Modify");
        JDialog modify=dialog("Modify Reservation");
        click(modify,"Choose seat"); seats=dialog("Select a Seat"); click(seats,"12B"); click(seats,"Confirm");
        click(modify,"Apply change"); click(await("change confirmation", () -> Arrays.stream(Window.getWindows()).filter(Window::isShowing).filter(w -> w instanceof JDialog && w != modify).findFirst().orElse(null)),"OK");
        select("12B (ECONOMY)");
        check(scalar("SELECT COUNT(*)"+ticket+" AND r.seat_label='12B'")==1,"seat change persisted");
    }
    static void reservations() throws Exception {
        ui(() -> {
            var tabs=visible(frame,JTabbedPane.class).findFirst().orElseThrow();
            tabs.setSelectedIndex(tabs.indexOfTab("My Reservations"));
            return null;
        });
    }
    static void reopen() throws Exception {
        login("cust1","cust123",false);
        reservations(); select("12B (ECONOMY)"); capture(frame,"after-restart");
        check(ui(() -> Arrays.stream(Window.getWindows()).noneMatch(w -> w instanceof JDialog && w.isShowing())),
              "no repeat notice on restart");
        click(frame,"Cancel Reservation");click(dialog("Confirm Cancellation"),"Yes");
        click(dialog("Cancellation Complete"),"OK");
        check(scalar("SELECT COUNT(*)"+ticket+" AND r.status='CANCELLED'")==1,"cancellation persisted");
        check(scalar("SELECT COUNT(*) FROM payments WHERE reservation_id IN (SELECT r.id"+ticket+
            ") AND amount>0 AND amount=refunded_amount AND status='REFUNDED'")==1,"full refund recorded");
        check(scalar("SELECT COUNT(*) FROM pragma_foreign_key_check")==0,"foreign keys intact");
    }
    public static void main(String[] args) {
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{error.printStackTrace();System.exit(1);});
        try {
            if(args.length!=3 || !Path.of(args[1], "skybook-test-only").toFile().isFile())
                throw new IllegalArgumentException("Use a disposable test directory with a skybook-test-only marker");
            System.setProperty("user.home",Path.of(args[1]).toAbsolutePath().toString());
            evidence=Files.createDirectories(Path.of(args[2]));
            java.util.Locale.setDefault(java.util.Locale.US);
            System.out.println(System.getProperty("os.name")+" "+System.getProperty("os.arch")+" Java "+System.getProperty("java.version"));
            frs.Main.main(new String[0]);
            frame=await("login window",()->Arrays.stream(Frame.getFrames()).filter(Frame::isShowing)
                .filter(JFrame.class::isInstance).map(JFrame.class::cast).findFirst().orElse(null));
            if ("book".equals(args[0])) { capture(frame,"login");book(); }
            else if ("reopen".equals(args[0])) reopen();
            else throw new IllegalArgumentException("Expected book or reopen");
            System.exit(0);
        } catch(Throwable error) { error.printStackTrace();System.exit(1); }
    }
}
