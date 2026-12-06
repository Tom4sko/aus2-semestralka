
package com.mycompany.aus.semestralka2.poi.model;

import com.mycompany.aus.semestralka2.model.BinaryData;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

public class POI implements BinaryData {

    private static final int NAME_LENGTH = 10;
    private static final int DESCRIPTION_LENGTH = 12;
    private static final int COORDINATE_SCALE = 5;

    private static final int SIZE_IN_BYTES =
            Integer.BYTES
            + NAME_LENGTH * Character.BYTES
            + DESCRIPTION_LENGTH * Character.BYTES
            + 2 * Double.BYTES
            + 2 * (Long.BYTES + Integer.BYTES);

    private int id;
    private String name;
    private String description;
    private double latitude;
    private double longitude;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public POI() {
    }

    public POI(int id, String name, String description,
               double latitude, double longitude) {

        this(
                id,
                name,
                description,
                latitude,
                longitude,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    public POI(int id, String name, String description,
               double latitude, double longitude,
               LocalDateTime createdAt, LocalDateTime updatedAt) {

        if (id <= 0) {
            throw new IllegalArgumentException("ID musí byť kladné.");
        }

        validateDetails(name, description);

        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException("Neplatná zemepisná šírka.");
        }

        if (!Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Neplatná zemepisná dĺžka.");
        }

        if (createdAt == null || updatedAt == null) {
            throw new IllegalArgumentException("Dátumy nesmú byť prázdne.");
        }

        this.id = id;
        this.name = name;
        this.description = description;
        this.latitude = normalizeCoordinate(latitude);
        this.longitude = normalizeCoordinate(longitude);
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    private void validateDetails(String name, String description) {
        if (name == null || name.isBlank() || name.length() > NAME_LENGTH) {
            throw new IllegalArgumentException("Názov musí obsahovať 1 až 10 znakov.");
        }

        if (description == null || description.length() > DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException("Popis môže obsahovať maximálne 12 znakov.");
        }
    }

    public void updateDetails(String name, String description) {
        validateDetails(name, description);

        this.name = name;
        this.description = description;
        this.updatedAt = LocalDateTime.now();
    }

    public static double normalizeCoordinate(double coordinate) {
        if (!Double.isFinite(coordinate)) {
            throw new IllegalArgumentException("Súradnica musí byť platné číslo.");
        }

        return BigDecimal.valueOf(coordinate)
                .setScale(COORDINATE_SCALE, RoundingMode.HALF_UP)
                .doubleValue();
    }

    public boolean hasPosition(double latitude, double longitude) {
        return Double.compare(this.latitude, normalizeCoordinate(latitude)) == 0
                && Double.compare(this.longitude, normalizeCoordinate(longitude)) == 0;
    }

    @Override
    public int getKey() {
        return id;
    }

    @Override
    public int getSizeInBytes() {
        return SIZE_IN_BYTES;
    }

    @Override
    public void writeTo(ByteBuffer buffer) {
        buffer.putInt(id);
        writeString(buffer, name, NAME_LENGTH);
        writeString(buffer, description, DESCRIPTION_LENGTH);
        buffer.putDouble(latitude);
        buffer.putDouble(longitude);
        writeDateTime(buffer, createdAt);
        writeDateTime(buffer, updatedAt);
    }

    @Override
    public void readFrom(ByteBuffer buffer) {
        id = buffer.getInt();
        name = readString(buffer, NAME_LENGTH);
        description = readString(buffer, DESCRIPTION_LENGTH);
        latitude = normalizeCoordinate(buffer.getDouble());
        longitude = normalizeCoordinate(buffer.getDouble());
        createdAt = readDateTime(buffer);
        updatedAt = readDateTime(buffer);
    }

    private void writeString(ByteBuffer buffer, String value, int length) {
        for (int i = 0; i < length; i++) {
            buffer.putChar(i < value.length() ? value.charAt(i) : '\0');
        }
    }

    private String readString(ByteBuffer buffer, int length) {
        StringBuilder result = new StringBuilder();

        for (int i = 0; i < length; i++) {
            char character = buffer.getChar();

            if (character != '\0') {
                result.append(character);
            }
        }

        return result.toString();
    }

    private void writeDateTime(ByteBuffer buffer, LocalDateTime dateTime) {
        buffer.putLong(dateTime.toEpochSecond(ZoneOffset.UTC));
        buffer.putInt(dateTime.getNano());
    }

    private LocalDateTime readDateTime(ByteBuffer buffer) {
        long seconds = buffer.getLong();
        int nanos = buffer.getInt();

        return LocalDateTime.ofEpochSecond(seconds, nanos, ZoneOffset.UTC);
    }

    @Override
    public String toString() {
        return "POI{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", description='" + description + '\'' +
                ", latitude=" + latitude +
                ", longitude=" + longitude +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
