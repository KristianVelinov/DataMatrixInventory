package com.inventory.api.item.domain;

import com.inventory.common.error.InvalidValueException;
import com.inventory.common.validation.Texts;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDate;

/**
 * Purchase data. Only the price is mandatory.
 *
 * @param price total paid for the whole recorded quantity, 0 if it cost nothing
 */
public record Purchase(LocalDate date, BigDecimal price, String supplier, String url) {

    private static final BigDecimal PRICE_LIMIT = new BigDecimal("10000000000"); // numeric(12,2)

    public Purchase {
        if (date != null && (date.getYear() < 1900 || date.getYear() > 9999)) {
            throw new InvalidValueException("purchase.date", "must be between the years 1900 and 9999");
        }
        price = normalisePrice(price);
        supplier = Texts.optional(supplier, "purchase.supplier", 150);
        url = checkUrl(Texts.optional(url, "purchase.url", 2048));
    }

    /**
     * Rejects a purchase date after {@code today}. Kept out of the constructor because "today"
     * depends on a clock, and loading a stored item must not.
     */
    public void requireNotAfter(LocalDate today) {
        if (date != null && date.isAfter(today)) {
            throw new InvalidValueException("purchase.date", "must not be in the future");
        }
    }

    private static BigDecimal normalisePrice(BigDecimal price) {
        if (price == null) {
            throw new InvalidValueException("purchase.price", "is required");
        }
        if (price.signum() < 0) {
            throw new InvalidValueException("purchase.price", "must not be negative");
        }
        // Compare before rescaling: a value like 1e999999999 would otherwise exhaust memory.
        if (price.compareTo(PRICE_LIMIT) >= 0) {
            throw new InvalidValueException("purchase.price", "is too large");
        }
        if (price.stripTrailingZeros().scale() > 2) {
            throw new InvalidValueException("purchase.price", "must have at most 2 decimal places");
        }
        return price.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static String checkUrl(String url) {
        if (url == null) {
            return null;
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            boolean web = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
            if (web && uri.getRawAuthority() != null) {
                return url;
            }
        } catch (URISyntaxException ignored) {
            // reported below
        }
        throw new InvalidValueException("purchase.url", "must be a valid http or https address");
    }
}
