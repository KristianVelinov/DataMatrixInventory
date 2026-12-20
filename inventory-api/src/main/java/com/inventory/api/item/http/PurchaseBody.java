package com.inventory.api.item.http;

import com.inventory.api.item.domain.Purchase;
import java.math.BigDecimal;
import java.time.LocalDate;

/** JSON form of purchase data, used in requests and responses. */
record PurchaseBody(LocalDate date, BigDecimal price, String supplier, String url) {

    Purchase toDomain() {
        return new Purchase(date, price, supplier, url);
    }

    static PurchaseBody from(Purchase purchase) {
        return new PurchaseBody(purchase.date(), purchase.price(), purchase.supplier(), purchase.url());
    }
}
