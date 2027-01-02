package io.embercrypt.client;
/** The 3.4 sheet has fully transparent cells 35–39. Keep logical IDs,
 * the sheet, resource lookup and all nonempty sprite indices unchanged. */
final class IconFallback {
    private IconFallback() {}
    static int resolve(int id) {
        return switch (id) {
            case 35 -> 44; // slash
            case 36 -> 23; // flame
            case 37 -> 47; // radiant star
            case 38 -> 7;  // orange flare
            case 39 -> 12; // eye
            default -> id;
        };
    }
}
