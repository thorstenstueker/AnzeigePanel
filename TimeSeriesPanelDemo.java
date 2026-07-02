import javax.swing.*;
import java.awt.*;
import java.util.Random;

/**
 * Demo für TimeSeriesPanel.
 *
 * Kompilieren:  javac TimeSeriesPanel.java TimeSeriesPanelDemo.java
 * Ausführen:    java TimeSeriesPanelDemo
 */
public class TimeSeriesPanelDemo {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(TimeSeriesPanelDemo::buildAndShow);
    }

    private static void buildAndShow() {
        JFrame frame = new JFrame("TimeSeriesPanel – Demo");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1000, 450);
        frame.setLocationRelativeTo(null);

        // 4 Kanäle, je eine Farbe
        Color[] colors = {
            new Color(0,   200, 255),   // Cyan
            new Color(80,  220,  80),   // Grün
            new Color(255, 140,  30),   // Orange
            new Color(220,  60, 220)    // Magenta
        };

        TimeSeriesPanel panel = new TimeSeriesPanel(4, colors);
        panel.setMaxTime(300);   // 5 Minuten = 300 Sekunden

        frame.add(panel);
        frame.setVisible(true);

        // Datensimulation: alle 100 ms ein Datensatz für alle 4 Kanäle
        Random rng     = new Random(7);
        double[] vals  = {60, 35, 85, 50};
        double[] times = {0};

        // Zwei Markierungen bereits beim Start setzen (werden später angezeigt)
        // werden von der Simulation gesetzt

        Timer timer = new Timer(100, null);
        timer.addActionListener(e -> {
            double t = times[0]++;

            for (int ch = 0; ch < 4; ch++) {
                vals[ch] += (rng.nextDouble() - 0.5) * 5.0;
                vals[ch]  = Math.max(2, Math.min(118, vals[ch]));
                panel.addDataPoint(ch, t, vals[ch]);
            }

            // Markierungen an bestimmten Zeitpunkten einfügen
            if (t == 60)  panel.addVerticalMarker(60,  "Phase 1 Start");
            if (t == 150) panel.addVerticalMarker(150, "Ereignis B");
            if (t == 240) panel.addVerticalMarker(240, "Ende Messung");

            if (t >= 300) timer.stop();
        });
        timer.start();
    }
}
