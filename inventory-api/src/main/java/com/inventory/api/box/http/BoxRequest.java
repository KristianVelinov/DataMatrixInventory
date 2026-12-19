package com.inventory.api.box.http;

import com.inventory.api.box.domain.BoxDetails;

/**
 * Body of create and update requests.
 *
 * @param version only for updates: the version the client last read
 */
record BoxRequest(String name, String description, String location, Long version) {

    BoxDetails toDetails() {
        return new BoxDetails(name, description, location);
    }
}
