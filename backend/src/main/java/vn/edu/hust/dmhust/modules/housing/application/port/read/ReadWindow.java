package vn.edu.hust.dmhust.modules.housing.application.port.read;

public record ReadWindow(long offset, int size, boolean descending) {}
