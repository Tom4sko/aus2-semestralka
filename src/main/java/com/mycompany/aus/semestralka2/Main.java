package com.mycompany.aus.semestralka2;

import com.mycompany.aus.semestralka2.poi.controller.POIController;
import com.mycompany.aus.semestralka2.poi.service.POIService;
import com.mycompany.aus.semestralka2.poi.view.MainWindow;
import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            POIService service = new POIService();
            MainWindow view = new MainWindow();
            new POIController(view, service);
        });
    }
}
