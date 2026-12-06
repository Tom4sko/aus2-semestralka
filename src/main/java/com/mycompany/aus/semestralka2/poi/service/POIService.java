
package com.mycompany.aus.semestralka2.poi.service;

import com.mycompany.aus.semestralka2.hashing.DynamicHashFile;
import com.mycompany.aus.semestralka2.model.Record;
import com.mycompany.aus.semestralka2.poi.model.POI;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class POIService implements AutoCloseable {

    private static final String DATA_PATH = "poi_data.bin";
    private static final String TRIE_PATH = "poi_data.trie";
    private static final int BLOCK_FACTOR = 3;
    private static final int MAX_POIS_PER_POSITION = 2;

    private static final String CSV_HEADER =
            "id;name;description;lat;lon;created_at;updated_at";

    private DynamicHashFile<POI> hashFile;

    public POIService() {
        File dataFile = new File(DATA_PATH);
        File trieFile = new File(TRIE_PATH);

        if (dataFile.exists() && trieFile.exists()) {
            hashFile = DynamicHashFile.load(DATA_PATH, TRIE_PATH, POI::new);
        } else if (!dataFile.exists() && !trieFile.exists()) {
            hashFile = new DynamicHashFile<>(DATA_PATH, TRIE_PATH, BLOCK_FACTOR, POI::new);
        } else {
            throw new IllegalStateException("Databázové súbory nie sú kompletné.");
        }
    }

    public void add(POI poi) {
        if (findById(poi.getId()) != null) {
            throw new IllegalArgumentException("POI s týmto ID už existuje.");
        }

        List<POI> existingPOIs = findByPosition(
                poi.getLatitude(),
                poi.getLongitude()
        );

        if (existingPOIs.size() >= MAX_POIS_PER_POSITION) {
            throw new IllegalArgumentException(
                    "Na tejto pozícii sa už nachádzajú dva POI."
            );
        }

        hashFile.insert(poi);
    }

    public POI findById(int id) {
        Record<POI> record = hashFile.find(id);

        return record == null ? null : record.getKey();
    }

    public List<POI> findByPosition(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException("Neplatná zemepisná šírka.");
        }

        if (!Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Neplatná zemepisná dĺžka.");
        }

        double normalizedLatitude = POI.normalizeCoordinate(latitude);
        double normalizedLongitude = POI.normalizeCoordinate(longitude);

        List<POI> result = new ArrayList<>();

        for (POI poi : getAll()) {
            if (poi.hasPosition(normalizedLatitude, normalizedLongitude)) {
                result.add(poi);
            }
        }

        return result;
    }

    public boolean updateById(int id, String name, String description) {
        POI poi = findById(id);

        if (poi == null) {
            return false;
        }

        poi.updateDetails(name, description);

        if (!hashFile.delete(id)) {
            return false;
        }

        hashFile.insert(poi);

        return true;
    }

    public boolean deleteById(int id) {
        return hashFile.delete(id);
    }

    public List<POI> getAll() {
        return hashFile.getAll();
    }

    public int getNextId() {
        int maxId = 0;

        for (POI poi : getAll()) {
            maxId = Math.max(maxId, poi.getKey());
        }

        if (maxId == Integer.MAX_VALUE) {
            throw new IllegalStateException("Nie je možné vygenerovať ďalšie ID.");
        }

        return maxId + 1;
    }

    public void exportToCsv(File file) throws IOException {
        List<String> lines = new ArrayList<>();

        lines.add(CSV_HEADER);

        for (POI poi : getAll()) {
            lines.add(
                    poi.getId() + ";"
                    + escapeCsv(poi.getName()) + ";"
                    + escapeCsv(poi.getDescription()) + ";"
                    + poi.getLatitude() + ";"
                    + poi.getLongitude() + ";"
                    + poi.getCreatedAt() + ";"
                    + poi.getUpdatedAt()
            );
        }

        Files.writeString(
                file.toPath(),
                String.join("\n", lines) + "\n",
                StandardCharsets.UTF_8
        );
    }

    public int importFromCsv(File file) throws IOException {
        String content = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        List<List<String>> rows = parseCsv(content);

        if (rows.isEmpty()) {
            throw new IllegalArgumentException("CSV súbor je prázdny.");
        }

        List<String> header = rows.get(0);

        if (!String.join(";", header).replace("\uFEFF", "").equalsIgnoreCase(CSV_HEADER)) {
            throw new IllegalArgumentException("CSV súbor má nesprávnu hlavičku.");
        }

        Map<Integer, POI> importedPOIs = new LinkedHashMap<>();

        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);

            if (row.size() == 1 && row.get(0).isBlank()) {
                continue;
            }

            if (row.size() != 7) {
                throw new IllegalArgumentException(
                        "Nesprávny počet údajov na riadku " + (i + 1) + "."
                );
            }

            try {
                int id = Integer.parseInt(row.get(0).trim());

                POI poi = new POI(
                        id,
                        row.get(1),
                        row.get(2),
                        Double.parseDouble(row.get(3).trim()),
                        Double.parseDouble(row.get(4).trim()),
                        LocalDateTime.parse(row.get(5).trim()),
                        LocalDateTime.parse(row.get(6).trim())
                );

                importedPOIs.put(id, poi);

            } catch (NumberFormatException | DateTimeParseException exception) {
                throw new IllegalArgumentException(
                        "Neplatné údaje na riadku " + (i + 1) + "."
                );
            }
        }

        List<POI> currentPOIs = getAll();
        List<POI> finalPOIs = new ArrayList<>();

        for (POI poi : currentPOIs) {
            if (!importedPOIs.containsKey(poi.getId())) {
                finalPOIs.add(poi);
            }
        }

        finalPOIs.addAll(importedPOIs.values());

        Map<String, Integer> positionCounts = new HashMap<>();

        for (POI poi : finalPOIs) {
            String position = getPositionKey(
                    poi.getLatitude(),
                    poi.getLongitude()
            );

            int count = positionCounts.merge(position, 1, Integer::sum);

            if (count > MAX_POIS_PER_POSITION) {
                throw new IllegalArgumentException(
                        "Na pozícii " + position + " by boli viac ako dva POI."
                );
            }
        }

        for (Integer id : importedPOIs.keySet()) {
            if (findById(id) != null && !hashFile.delete(id)) {
                throw new IllegalStateException(
                        "Nepodarilo sa nahradiť POI s ID " + id + "."
                );
            }
        }

        for (POI poi : importedPOIs.values()) {
            hashFile.insert(poi);
        }

        return importedPOIs.size();
    }

    private String getPositionKey(double latitude, double longitude) {
        return POI.normalizeCoordinate(latitude) + ";"
                + POI.normalizeCoordinate(longitude);
    }

    private String escapeCsv(String value) {
        if (value.contains(";") || value.contains("\"")
                || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }

        return value;
    }

    private List<List<String>> parseCsv(String content) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();

        boolean insideQuotes = false;

        for (int i = 0; i < content.length(); i++) {
            char character = content.charAt(i);

            if (character == '"') {
                if (insideQuotes && i + 1 < content.length()
                        && content.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else if (!insideQuotes && field.length() == 0) {
                    insideQuotes = true;
                } else if (insideQuotes) {
                    insideQuotes = false;
                } else {
                    throw new IllegalArgumentException("Nesprávny formát CSV.");
                }

            } else if (character == ';' && !insideQuotes) {
                row.add(field.toString());
                field.setLength(0);

            } else if ((character == '\n' || character == '\r') && !insideQuotes) {
                if (character == '\r' && i + 1 < content.length()
                        && content.charAt(i + 1) == '\n') {
                    i++;
                }

                row.add(field.toString());
                field.setLength(0);

                rows.add(row);
                row = new ArrayList<>();

            } else {
                field.append(character);
            }
        }

        if (insideQuotes) {
            throw new IllegalArgumentException("Neukončená úvodzovka v CSV súbore.");
        }

        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            rows.add(row);
        }

        return rows;
    }

    @Override
    public void close() {
        if (hashFile != null) {
            hashFile.close();
        }
    }
}
