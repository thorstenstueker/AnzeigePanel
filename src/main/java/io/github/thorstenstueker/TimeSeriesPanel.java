package io.github.thorstenstueker;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

/**
 * A Swing {@link JPanel} that displays multiple data channels as live line charts
 * over a configurable time range.
 *
 * <h2>Features</h2>
 * <ul>
 *   <li>1–10 independently coloured channels</li>
 *   <li>Y-axis fixed to 0–120; X-axis covers 0 to {@link #setMaxTime(double)} seconds</li>
 *   <li>Streaming: call {@link #addDataPoint(int, double, double)} from any thread</li>
 *   <li>Vertical marker lines with text labels ({@link #addVerticalMarker(double, String)})</li>
 *   <li><b>Scale mode</b> – 1 px/s, horizontally scrollable, auto-scrolls to newest point</li>
 *   <li><b>Non-Scale mode</b> – chart fits the actual panel size (default)</li>
 *   <li>Mode toggle button at the top-right corner</li>
 * </ul>
 *
 * <h2>Minimal example</h2>
 * <pre>{@code
 * TimeSeriesPanel panel = new TimeSeriesPanel(2,
 *         new Color[]{Color.CYAN, Color.GREEN});
 * panel.setMaxTime(300);               // 5 minutes
 * frame.add(panel);
 *
 * // from any thread:
 * panel.addDataPoint(0, t, value);
 * panel.addVerticalMarker(60.0, "Start");
 * }</pre>
 */
public class TimeSeriesPanel extends JPanel {

    // ── Public data types ─────────────────────────────────────────────────────

    /**
     * An immutable vertical marker line placed at a specific time position.
     *
     * @param time  position on the X-axis in seconds
     * @param label text drawn alongside the marker line
     */
    public record VerticalMarker(double time, String label) {}

    // ── Private internals ─────────────────────────────────────────────────────

    private static final int    MARGIN_LEFT   = 52;
    private static final int    MARGIN_RIGHT  = 18;
    private static final int    MARGIN_TOP    = 14;
    private static final int    MARGIN_BOTTOM = 32;
    private static final double Y_MAX         = 120.0;

    private static final class ChannelData {
        final Color          color;
        final List<double[]> points = new ArrayList<>();  // [time, value]
        ChannelData(Color c) { color = c; }
    }

    private final ChannelData[]        channels;
    private final List<VerticalMarker> markers   = new ArrayList<>();
    private       double               maxTime   = 3600.0;
    private       boolean              scaleMode = false;

    private final DrawPanel   drawPanel;
    private final JScrollPane scrollPane;
    private final JButton     modeButton;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Creates a new {@code TimeSeriesPanel}.
     *
     * @param channelCount number of channels to display (1–10)
     * @param colors       array of at least {@code channelCount} colours;
     *                     {@code colors[i]} is used for channel {@code i}
     * @throws IllegalArgumentException if {@code channelCount} is not in [1, 10]
     *                                  or {@code colors} is too short
     */
    public TimeSeriesPanel(int channelCount, Color[] colors) {
        if (channelCount < 1 || channelCount > 10)
            throw new IllegalArgumentException(
                    "channelCount must be 1–10, was " + channelCount);
        if (colors == null || colors.length < channelCount)
            throw new IllegalArgumentException(
                    "colors array must have at least channelCount entries");

        channels = new ChannelData[channelCount];
        for (int i = 0; i < channelCount; i++)
            channels[i] = new ChannelData(colors[i]);

        setLayout(new BorderLayout());

        drawPanel = new DrawPanel();
        scrollPane = new JScrollPane(drawPanel,
                JScrollPane.VERTICAL_SCROLLBAR_NEVER,
                JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setBorder(null);
        scrollPane.getHorizontalScrollBar().setUnitIncrement(20);
        add(scrollPane, BorderLayout.CENTER);

        modeButton = new JButton("Scale");
        modeButton.setMargin(new Insets(2, 8, 2, 8));
        modeButton.setFocusPainted(false);
        modeButton.setToolTipText("Switch between Scale and Non-Scale mode");
        modeButton.addActionListener(e -> toggleMode());

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 2));
        topBar.setOpaque(false);
        topBar.add(modeButton);
        add(topBar, BorderLayout.NORTH);
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Sets the full time range that the X-axis covers (in seconds).
     * <p>Default: {@code 3600} (60 minutes).</p>
     * <p>Thread-safe.</p>
     *
     * @param seconds total time range, e.g. {@code 1200} for 20 minutes
     */
    public void setMaxTime(double seconds) {
        synchronized (this) { maxTime = seconds; }
        SwingUtilities.invokeLater(() -> {
            drawPanel.revalidate();
            drawPanel.repaint();
        });
    }

    /**
     * Returns the current time range in seconds.
     *
     * @return maxTime as set via {@link #setMaxTime(double)}
     */
    public synchronized double getMaxTime() { return maxTime; }

    /**
     * Appends a single data point to the specified channel.
     * <p>Can be called from any thread; repaint is dispatched on the EDT.</p>
     *
     * @param channel zero-based channel index (0 to {@code channelCount - 1})
     * @param time    time stamp in seconds (X position)
     * @param value   value in [0, 120] (Y position); values outside the range
     *                are drawn but clipped visually
     * @throws IllegalArgumentException if {@code channel} is out of range
     */
    public void addDataPoint(int channel, double time, double value) {
        if (channel < 0 || channel >= channels.length)
            throw new IllegalArgumentException(
                    "channel index out of range: " + channel + " (max " + (channels.length - 1) + ")");
        synchronized (channels[channel].points) {
            channels[channel].points.add(new double[]{time, value});
        }
        SwingUtilities.invokeLater(() -> {
            drawPanel.repaint();
            if (scaleMode) scrollToEnd();
        });
    }

    /**
     * Adds a vertical marker line with a label at the given time position.
     * <p>Multiple markers may be added at the same or different time positions.</p>
     * <p>Thread-safe.</p>
     *
     * @param time  X position in seconds
     * @param label text displayed next to the marker line (rotated 90°)
     */
    public void addVerticalMarker(double time, String label) {
        synchronized (markers) {
            markers.add(new VerticalMarker(time, label));
        }
        SwingUtilities.invokeLater(drawPanel::repaint);
    }

    /**
     * Removes all vertical markers.
     * <p>Thread-safe.</p>
     */
    public void clearMarkers() {
        synchronized (markers) { markers.clear(); }
        SwingUtilities.invokeLater(drawPanel::repaint);
    }

    /**
     * Clears all data points from every channel and removes all markers.
     * <p>Thread-safe.</p>
     */
    public void clear() {
        for (ChannelData ch : channels)
            synchronized (ch.points) { ch.points.clear(); }
        synchronized (markers) { markers.clear(); }
        SwingUtilities.invokeLater(drawPanel::repaint);
    }

    /**
     * Returns the current display mode.
     *
     * @return {@code true} if Scale mode is active, {@code false} for Non-Scale mode
     */
    public boolean isScaleMode() { return scaleMode; }

    /**
     * Programmatically switches to the given display mode.
     *
     * @param scale {@code true} activates Scale mode, {@code false} activates Non-Scale mode
     */
    public void setScaleMode(boolean scale) {
        if (scaleMode != scale) toggleMode();
    }

    /**
     * Returns the number of channels this panel was created with.
     *
     * @return channel count (1–10)
     */
    public int getChannelCount() { return channels.length; }

    // ── Private helpers ───────────────────────────────────────────────────────

    private void toggleMode() {
        scaleMode = !scaleMode;
        modeButton.setText(scaleMode ? "Non-Scale" : "Scale");
        drawPanel.revalidate();
        drawPanel.repaint();
        if (scaleMode) scrollToEnd();
    }

    private void scrollToEnd() {
        JScrollBar sb = scrollPane.getHorizontalScrollBar();
        sb.setValue(sb.getMaximum());
    }

    // ── Inner drawing panel ───────────────────────────────────────────────────

    private class DrawPanel extends JPanel implements Scrollable {

        DrawPanel() { setBackground(new Color(16, 18, 22)); }

        // Scrollable ──────────────────────────────────────────────────────────
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 20; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 200; }
        @Override public boolean getScrollableTracksViewportHeight() { return true; }
        @Override public boolean getScrollableTracksViewportWidth()  { return !scaleMode; }

        @Override
        public Dimension getPreferredSize() {
            if (scaleMode) {
                int w = (int) maxTime + MARGIN_LEFT + MARGIN_RIGHT;
                return new Dimension(w, 400);
            }
            return super.getPreferredSize();
        }

        // Painting ────────────────────────────────────────────────────────────
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                        RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int plotW = getWidth()  - MARGIN_LEFT - MARGIN_RIGHT;
                int plotH = getHeight() - MARGIN_TOP  - MARGIN_BOTTOM;
                if (plotW < 2 || plotH < 2) return;

                drawGrid    (g2, plotW, plotH);
                drawAxes    (g2, plotW, plotH);
                drawMarkers (g2, plotW, plotH);
                drawChannels(g2, plotW, plotH);
            } finally {
                g2.dispose();
            }
        }

        private void drawGrid(Graphics2D g2, int plotW, int plotH) {
            g2.setColor(new Color(40, 44, 54));
            g2.setStroke(new BasicStroke(0.5f));
            for (int v = 0; v <= 120; v += 10) {
                int sy = MARGIN_TOP + valueToY(v, plotH);
                g2.drawLine(MARGIN_LEFT, sy, MARGIN_LEFT + plotW, sy);
            }
            double step = niceTimeStep();
            for (double t = 0; t <= maxTime; t += step) {
                int sx = MARGIN_LEFT + timeToX(t, plotW);
                g2.drawLine(sx, MARGIN_TOP, sx, MARGIN_TOP + plotH);
            }
        }

        private void drawAxes(Graphics2D g2, int plotW, int plotH) {
            g2.setColor(new Color(160, 165, 180));
            g2.setStroke(new BasicStroke(1.0f));
            g2.drawLine(MARGIN_LEFT, MARGIN_TOP, MARGIN_LEFT, MARGIN_TOP + plotH);
            g2.drawLine(MARGIN_LEFT, MARGIN_TOP + plotH,
                        MARGIN_LEFT + plotW, MARGIN_TOP + plotH);

            Font        fnt = new Font("SansSerif", Font.PLAIN, 10);
            g2.setFont(fnt);
            FontMetrics fm  = g2.getFontMetrics();

            // Y labels
            for (int v = 0; v <= 120; v += 10) {
                int    sy  = MARGIN_TOP + valueToY(v, plotH);
                String lbl = String.valueOf(v);
                int    lw  = fm.stringWidth(lbl);
                g2.drawLine(MARGIN_LEFT - 4, sy, MARGIN_LEFT, sy);
                g2.drawString(lbl, MARGIN_LEFT - lw - 6, sy + fm.getAscent() / 2 - 1);
            }

            // X labels
            double step      = niceTimeStep();
            int    prevRight = -1;
            for (double t = 0; t <= maxTime; t += step) {
                int    sx  = MARGIN_LEFT + timeToX(t, plotW);
                String lbl = formatTime(t);
                int    lw  = fm.stringWidth(lbl);
                g2.drawLine(sx, MARGIN_TOP + plotH, sx, MARGIN_TOP + plotH + 4);
                int lblX = sx - lw / 2;
                if (lblX > prevRight + 2) {
                    g2.drawString(lbl, lblX, MARGIN_TOP + plotH + 4 + fm.getAscent());
                    prevRight = lblX + lw;
                }
            }
        }

        private void drawMarkers(Graphics2D g2, int plotW, int plotH) {
            float[]   dash = {6f, 4f};
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT,
                    BasicStroke.JOIN_MITER, 1f, dash, 0));

            List<VerticalMarker> snap;
            synchronized (markers) { snap = new ArrayList<>(markers); }

            Font markerFont = new Font("SansSerif", Font.BOLD, 10);
            for (VerticalMarker m : snap) {
                int sx = MARGIN_LEFT + timeToX(m.time(), plotW);
                g2.setColor(new Color(255, 215, 40, 200));
                g2.drawLine(sx, MARGIN_TOP, sx, MARGIN_TOP + plotH);

                // Label rotated 90° clockwise
                Graphics2D g3 = (Graphics2D) g2.create();
                g3.setFont(markerFont);
                g3.setColor(new Color(255, 230, 80));
                g3.translate(sx + 12, MARGIN_TOP + 4);
                g3.rotate(Math.PI / 2);
                g3.drawString(m.label(), 0, 0);
                g3.dispose();
            }
        }

        private void drawChannels(Graphics2D g2, int plotW, int plotH) {
            Shape oldClip = g2.getClip();
            g2.setClip(new Rectangle(MARGIN_LEFT, MARGIN_TOP, plotW, plotH));
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            for (ChannelData ch : channels) {
                double[][] pts;
                synchronized (ch.points) {
                    if (ch.points.size() < 2) continue;
                    pts = ch.points.toArray(new double[0][]);
                }
                g2.setColor(ch.color);
                GeneralPath path  = new GeneralPath(GeneralPath.WIND_NON_ZERO, pts.length);
                boolean     first = true;
                for (double[] pt : pts) {
                    float sx = MARGIN_LEFT + timeToX(pt[0], plotW);
                    float sy = MARGIN_TOP  + valueToY(pt[1], plotH);
                    if (first) { path.moveTo(sx, sy); first = false; }
                    else         path.lineTo(sx, sy);
                }
                g2.draw(path);
            }
            g2.setClip(oldClip);
        }

        // Coordinate helpers ──────────────────────────────────────────────────

        private int timeToX(double time, int plotW) {
            double t; synchronized (TimeSeriesPanel.this) { t = maxTime; }
            return (int) Math.round(time / t * plotW);
        }

        private int valueToY(double value, int plotH) {
            return (int) Math.round((1.0 - value / Y_MAX) * plotH);
        }

        /** Picks a grid time step that results in roughly 8–12 vertical lines. */
        private double niceTimeStep() {
            double raw  = maxTime / 10.0;
            int[]  nice = {10, 15, 20, 30, 60, 120, 300, 600, 900, 1200, 1800};
            for (int n : nice) if (n >= raw) return n;
            return 1800;
        }

        private String formatTime(double seconds) {
            int min = (int) (seconds / 60);
            int sec = (int) (seconds % 60);
            return (maxTime <= 300)
                    ? String.format("%d:%02d", min, sec)
                    : min + "m";
        }
    }
}
