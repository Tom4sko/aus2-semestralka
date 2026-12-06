
package com.mycompany.aus.semestralka2.poi.controller;

import com.mycompany.aus.semestralka2.poi.model.POI;
import com.mycompany.aus.semestralka2.poi.service.POIService;
import com.mycompany.aus.semestralka2.poi.view.MainWindow;

import javax.swing.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.util.List;

public class POIController {

    private final MainWindow view;
    private final POIService service;

    public POIController(MainWindow view, POIService service) {
        this.view = view;
        this.service = service;

        initializeListeners();
        refreshPOIs();

        view.setVisible(true);
    }

    private void initializeListeners() {
        view.getAddButton().addActionListener(event -> addPOI());
        view.getFindButton().addActionListener(event -> findPOIByPosition());
        view.getFindByIdButton().addActionListener(event -> findPOIById());
        view.getEditButton().addActionListener(event -> editPOI());
        view.getDeleteButton().addActionListener(event -> deletePOI());
        view.getClearFilterButton().addActionListener(event -> clearFilter());
        view.getExportButton().addActionListener(event -> exportCSV());
        view.getImportButton().addActionListener(event -> importCSV());

        view.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                service.close();
            }
        });
    }

    private void refreshPOIs() {
        view.displayPOIs(service.getAll());
    }

    private void clearFilter() {
        refreshPOIs();
        view.setStatusMessage("Filter bol zrušený. Zobrazené sú všetky POI.");
    }

    private void addPOI() {
        try {
            String input = view.showAddDialog();

            if (input == null) {
                return;
            }

            String[] values = input.split(";", -1);

            if (values.length != 4) {
                throw new IllegalArgumentException("Neplatné údaje.");
            }

            int id = service.getNextId();

            double latitude = Double.parseDouble(values[2].replace(',', '.'));
            double longitude = Double.parseDouble(values[3].replace(',', '.'));

            POI poi = new POI(id, values[0], values[1], latitude, longitude);

            service.add(poi);
            refreshPOIs();

            view.setStatusMessage("POI s ID " + id + " bol pridaný.");

        } catch (NumberFormatException exception) {
            view.showError("GPS súradnice musia byť čísla.");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            view.showError(exception.getMessage());
        }
    }

    private void findPOIByPosition() {
        try {
            String input = view.showPositionDialog();

            if (input == null) {
                return;
            }

            String[] values = input.split(";", -1);

            if (values.length != 2) {
                throw new IllegalArgumentException("Neplatné GPS súradnice.");
            }

            double latitude = Double.parseDouble(values[0].replace(',', '.'));
            double longitude = Double.parseDouble(values[1].replace(',', '.'));

            List<POI> pois = service.findByPosition(latitude, longitude);

            view.displayPOIs(pois);

            if (pois.isEmpty()) {
                view.setStatusMessage("Na zadanej pozícii sa nenachádza žiadny POI.");
            } else {
                view.setStatusMessage("Na zadanej pozícii nájdených POI: " + pois.size());
            }

        } catch (NumberFormatException exception) {
            view.showError("GPS súradnice musia byť čísla.");
        } catch (IllegalArgumentException exception) {
            view.showError(exception.getMessage());
        }
    }

    private void findPOIById() {
        try {
            String input = view.showIdDialog("Vyhľadať POI podľa ID");

            if (input == null || input.isBlank()) {
                return;
            }

            int id = Integer.parseInt(input.trim());
            POI poi = service.findById(id);

            if (poi == null) {
                view.displayPOIs(List.of());
                view.setStatusMessage("POI s ID " + id + " nebol nájdený.");
                return;
            }

            view.displayPOIs(List.of(poi));
            view.setStatusMessage("Nájdený POI s ID " + id + ".");

        } catch (NumberFormatException exception) {
            view.showError("ID musí byť celé číslo.");
        }
    }

    private void editPOI() {
        try {
            Integer id = view.getSelectedPOIId();

            if (id == null) {
                view.showMessage("Najskôr označte POI, ktorý chcete upraviť.");
                return;
            }

            POI poi = service.findById(id);

            if (poi == null) {
                view.showMessage("Vybraný POI už neexistuje.");
                refreshPOIs();
                return;
            }

            String[] values = view.showEditDialog(poi);

            if (values == null) {
                return;
            }

            boolean updated = service.updateById(
                    id,
                    values[0],
                    values[1]
            );

            if (updated) {
                refreshPOIs();
                view.setStatusMessage("POI s ID " + id + " bol upravený.");
            } else {
                view.showMessage("POI sa nepodarilo upraviť.");
            }

        } catch (IllegalArgumentException exception) {
            view.showError(exception.getMessage());
        }
    }

    private void deletePOI() {
        try {
            Integer id = view.getSelectedPOIId();

            if (id == null) {
                String input = view.showIdDialog("Vymazať POI");

                if (input == null || input.isBlank()) {
                    return;
                }

                id = Integer.parseInt(input.trim());
            }

            int result = JOptionPane.showConfirmDialog(
                    view,
                    "Naozaj chcete vymazať POI s ID " + id + "?",
                    "Potvrdenie vymazania",
                    JOptionPane.YES_NO_OPTION
            );

            if (result != JOptionPane.YES_OPTION) {
                return;
            }

            boolean deleted = service.deleteById(id);

            if (deleted) {
                refreshPOIs();
                view.setStatusMessage("POI s ID " + id + " bol vymazaný.");
            } else {
                view.showMessage("POI s týmto ID neexistuje.");
            }

        } catch (NumberFormatException exception) {
            view.showError("ID musí byť celé číslo.");
        }
    }

    private void exportCSV() {
        try {
            File file = view.chooseCsvFile(true);

            if (file == null) {
                return;
            }

            service.exportToCsv(file);

            view.setStatusMessage("Exportovaných POI: " + service.getAll().size());
            view.showMessage("Export bol úspešný.\nSúbor: " + file.getAbsolutePath());

        } catch (IOException exception) {
            view.showError("Nepodarilo sa exportovať CSV súbor: " + exception.getMessage());
        }
    }

    private void importCSV() {
        try {
            File file = view.chooseCsvFile(false);

            if (file == null) {
                return;
            }

            int importedCount = service.importFromCsv(file);

            refreshPOIs();

            view.setStatusMessage("Importovaných POI: " + importedCount);
            view.showMessage("Import bol úspešný.\nPočet importovaných POI: " + importedCount);

        } catch (IOException | IllegalArgumentException exception) {
            view.showError("Import sa nepodaril: " + exception.getMessage());
        }
    }
}
