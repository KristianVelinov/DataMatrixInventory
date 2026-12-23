package com.inventory.client.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** @param price the total paid for the whole quantity */
public record Purchase(LocalDate date, BigDecimal price, String supplier, String url) {
}
