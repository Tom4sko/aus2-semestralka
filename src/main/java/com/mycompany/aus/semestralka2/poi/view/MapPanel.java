
package com.mycompany.aus.semestralka2.poi.view;

import com.mycompany.aus.semestralka2.poi.model.POI;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class MapPanel extends JPanel {

    private List<POI> pois = new ArrayList<>();

    public MapPanel() {
        setBackground(Color.WHITE);
    }

    public void displayPOIs(List<POI> pois) {
        this.pois = new ArrayList<>(pois);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);

        Graphics2D g = (Graphics2D) graphics.create();

        g.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );

        drawGrid(g);

        if (pois.isEmpty()) {
            g.setColor(Color.GRAY);
            g.drawString("Žiadne POI na zobrazenie", 30, 40);
            g.dispose();
            return;
        }

        double minLat = pois.stream()
                .mapToDouble(POI::getLatitude)
                .min()
                .orElse(0);

        double maxLat = pois.stream()
                .mapToDouble(POI::getLatitude)
                .max()
                .orElse(0);

        double minLon = pois.stream()
                .mapToDouble(POI::getLongitude)
                .min()
                .orElse(0);

        double maxLon = pois.stream()
                .mapToDouble(POI::getLongitude)
                .max()
                .orElse(0);

        double latRange = Math.max(maxLat - minLat, 0.01);
        double lonRange = Math.max(maxLon - minLon, 0.01);

        int padding = 50;
        int availableWidth = getWidth() - 2 * padding;
        int availableHeight = getHeight() - 2 * padding;

        for (POI poi : pois) {
            int x = padding + (int) (
                    (poi.getLongitude() - minLon) / lonRange * availableWidth
            );

            int y = getHeight() - padding - (int) (
                    (poi.getLatitude() - minLat) / latRange * availableHeight
            );

            g.setColor(new Color(45, 120, 190));
            g.fillOval(x - 7, y - 7, 14, 14);

            g.setColor(Color.WHITE);
            g.drawOval(x - 7, y - 7, 14, 14);

            g.setColor(new Color(35, 49, 69));
            g.drawString(poi.getName() + " (" + poi.getKey() + ")", x + 12, y - 8);
        }

        g.dispose();
    }

    private void drawGrid(Graphics2D g) {
        g.setColor(new Color(235, 239, 245));

        for (int x = 0; x < getWidth(); x += 40) {
            g.drawLine(x, 0, x, getHeight());
        }

        for (int y = 0; y < getHeight(); y += 40) {
            g.drawLine(0, y, getWidth(), y);
        }
    }
}
