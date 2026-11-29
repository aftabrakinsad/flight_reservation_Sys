package frs.business.control;

import java.util.UUID;

/**
 * No real card network is contacted. Deterministic for demo/test purposes:
 * a card number ending in "0002" is always declined, everything else is approved.
 */
public final class SimulatedGateway {
    private SimulatedGateway() {}

    public static GatewayResponse charge(PaymentDetails details, double amount) {
        if (details.getCardNumberDigits().endsWith("0002")) {
            return GatewayResponse.declined("Card declined by issuer (simulated).");
        }
        return GatewayResponse.approved("SIM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
    }
}
