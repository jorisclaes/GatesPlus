package be.jorisclaes.gatesplus.storage;

/** Kept blocks of one kind; they can only be claimed in the dimension they came from. */
public record PendingItem(String dimension, String item) {}
