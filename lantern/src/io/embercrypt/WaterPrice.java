package io.embercrypt;

/** Price adapter exclusively for the old VaultNet.Water panel. FireView
 * owns the free reroll action. Never mutate a player's wallet or credits. */
final class WaterPrice {
    private WaterPrice() {}
    static int legacy(int price) {
        // -1 means free in FireBuild, while the legacy UI has no free button.
        // Pass all other values through, including malformed negative prices:
        // retaining VaultNet.Water validation is deliberate.
        return price == -1 ? 0 : price;
    }
}
