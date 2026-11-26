package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.time.LocalDate;

/** A room type's latest capacity and its current rent. */
public record RoomTypeFiguresRow(
    int capacityVersion, int bedCapacity, Long monthlyRent, LocalDate rentEffectiveFrom) {}
