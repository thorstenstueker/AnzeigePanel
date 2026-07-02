# AnzeigePanel – TimeSeriesPanel

A lightweight, dependency-free Swing panel for displaying live streaming time-series data as line charts.

![Demo screenshot](docs/demo.png)

## Features

- **1–10 independently coloured channels**
- **Y-axis** fixed 0 → 120; **X-axis** covers a configurable time range (20–60 min or any duration)
- **Streaming**: add data points from any thread; the panel repaints automatically
- **Vertical marker lines** with text labels at arbitrary time positions
- **Scale mode** – fixed 1 px/s width, horizontally scrollable, auto-scrolls to the newest point
- **Non-Scale mode** – chart scales to fit the current panel size (default)
- **Mode toggle button** in the top-right corner

---

## Maven dependency

Add the GitHub Pages repository and the dependency to your `pom.xml`:

```xml
<repositories>
    <repository>
        <id>thorstenstueker-github</id>
        <name>Thorsten Stueker – GitHub Pages Maven Repo</name>
        <url>https://thorstenstueker.github.io/AnzeigePanel</url>
    </repository>
</repositories>

<dependencies>
    <dependency>
        <groupId>io.github.thorstenstueker</groupId>
        <artifactId>anzeige-panel</artifactId>
        <version>1.0.0</version>
    </dependency>
</dependencies>
```

### Gradle (Groovy DSL)

```groovy
repositories {
    maven { url 'https://thorstenstueker.github.io/AnzeigePanel' }
}
dependencies {
    implementation 'io.github.thorstenstueker:anzeige-panel:1.0.0'
}
```

### Gradle (Kotlin DSL)

```kotlin
repositories {
    maven("https://thorstenstueker.github.io/AnzeigePanel")
}
dependencies {
    implementation("io.github.thorstenstueker:anzeige-panel:1.0.0")
}
```

> **Requires Java 21+.** No additional runtime dependencies.

---

## Quick start

```java
import io.github.thorstenstueker.TimeSeriesPanel;
import javax.swing.*;
import java.awt.*;

public class MyApp {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("My Chart");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(900, 400);

            // Create panel: 3 channels, one colour each
            TimeSeriesPanel panel = new TimeSeriesPanel(3, new Color[]{
                Color.CYAN, Color.GREEN, Color.ORANGE
            });
            panel.setMaxTime(1200);   // 20-minute window

            frame.add(panel);
            frame.setVisible(true);

            // Stream data from a background thread
            new Thread(() -> {
                for (double t = 0; t <= 1200; t += 1.0) {
                    panel.addDataPoint(0, t, 60 + Math.sin(t / 30) * 20);
                    panel.addDataPoint(1, t, 40 + Math.cos(t / 20) * 15);
                    panel.addDataPoint(2, t, 80);

                    if (t == 300) panel.addVerticalMarker(300, "Phase 2");
                    if (t == 900) panel.addVerticalMarker(900, "Alert");

                    Thread.sleep(50);   // 20 Hz simulation
                }
            }).start();
        });
    }
}
```

---

## API Reference

### Constructor

```java
TimeSeriesPanel(int channelCount, Color[] colors)
```

| Parameter | Type | Description |
|---|---|---|
| `channelCount` | `int` | Number of channels to display. Must be **1–10**. |
| `colors` | `Color[]` | Array of at least `channelCount` colours. Index matches channel index. |

Throws `IllegalArgumentException` if `channelCount` is out of range or `colors` is too short.

---

### Data input

#### `addDataPoint(int channel, double time, double value)`

Appends one sample to the given channel. **Thread-safe** – may be called from any thread.

| Parameter | Type | Description |
|---|---|---|
| `channel` | `int` | Zero-based channel index (0 … channelCount − 1) |
| `time` | `double` | Time stamp in **seconds** (X position) |
| `value` | `double` | Value in [0, 120] (Y position). Values outside the range are drawn but visually clipped. |

```java
panel.addDataPoint(0, 12.5, 78.3);
```

#### `addVerticalMarker(double time, String label)`

Places a dashed vertical line at `time` seconds with a rotated text label. Multiple markers at the same or different positions are supported. **Thread-safe.**

```java
panel.addVerticalMarker(60.0, "Phase 1 Start");
panel.addVerticalMarker(150.0, "Alarm");
```

---

### Configuration

#### `setMaxTime(double seconds)`

Sets the full time range the X-axis covers. Default: **3600** (60 minutes). **Thread-safe.**

```java
panel.setMaxTime(300);    // 5 minutes
panel.setMaxTime(3600);   // 60 minutes
```

#### `getMaxTime()` → `double`

Returns the current time range in seconds.

---

### Display mode

#### `isScaleMode()` → `boolean`

Returns `true` when Scale mode is active.

#### `setScaleMode(boolean scale)`

Switches the display mode programmatically (same effect as the toggle button).

```java
panel.setScaleMode(true);   // activate Scale mode
panel.setScaleMode(false);  // activate Non-Scale mode
```

| Mode | Behaviour |
|---|---|
| **Non-Scale** (default) | Chart scales to the current panel dimensions. |
| **Scale** | Panel width = `maxTime` pixels (1 px/s), horizontal scrollbar appears, view auto-scrolls to the newest data point. |

---

### Utility

#### `clear()`

Removes all data points from every channel **and** all vertical markers. **Thread-safe.**

#### `clearMarkers()`

Removes only the vertical markers, keeps all channel data. **Thread-safe.**

#### `getChannelCount()` → `int`

Returns the number of channels this panel was created with.

---

## Coordinate system

| Axis | Range | Direction |
|---|---|---|
| X | 0 … `maxTime` seconds | left → right |
| Y | 0 … 120 | bottom → top (0 at the bottom) |

---

## Publishing a new version

1. Update `<version>` in `pom.xml`
2. Push your changes and create a **GitHub Release** (tag = new version, e.g. `v1.1.0`)
3. The **Publish** GitHub Actions workflow triggers automatically and deploys the new artifacts to the `gh-pages` branch

Alternatively, trigger the workflow manually from **Actions → Publish to GitHub Pages Maven Repository → Run workflow**.

> **First-time setup**: Enable GitHub Pages for the repository  
> (Settings → Pages → Source: **Deploy from a branch** → Branch: `gh-pages` / `/ (root)`).

---

## Building locally

```bash
# compile and package
mvn package

# deploy artifacts to target/mvn-repo/ for inspection
mvn deploy

# run the standalone demo (no Maven required)
javac TimeSeriesPanel.java TimeSeriesPanelDemo.java
java TimeSeriesPanelDemo
```

---

## License

MIT © Thorsten Stueker
