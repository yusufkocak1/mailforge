package com.mailforge.delivery;

public final class DeliveryControllerAccess {

    public static String csv(String value) {
        return DeliveryController.csv(value);
    }

    private DeliveryControllerAccess() {}
}
