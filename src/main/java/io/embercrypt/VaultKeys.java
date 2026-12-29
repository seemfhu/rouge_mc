package io.embercrypt;

import net.minecraftforge.fml.ModList;

/** Reserve the native spellbook, wheel and modifier defaults when Iron is installed. */
public final class VaultKeys {
    private VaultKeys(){}
    public static final boolean IRON=ModList.get().isLoaded("irons_spellbooks");
    public static final int CAMERA=IRON?295:86, DASH=IRON?88:342, REROLL=IRON?89:82;
    public static final String CAMERA_NAME=IRON?"F6":"V", DASH_NAME=IRON?"X":"Alt", REROLL_NAME=IRON?"Y":"R";
}
