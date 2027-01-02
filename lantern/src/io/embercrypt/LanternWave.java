package io.embercrypt;
import java.util.Locale;

/** Display of the 3.4.0 wave rules. Count is the size at spawn, not enemies remaining.
 * Legacy runs may have retained original checkpoints. Use the server's own reward calculation. */
public final class LanternWave {
    private LanternWave(){}
    public static int size(int wave){return Endless.count(wave);}
    private static String factor(double rate,int wave){
        double value=Math.pow(rate,Math.max(0,wave-1));
        return !Double.isFinite(value)||value>Integer.MAX_VALUE?"上限":String.format(Locale.ROOT,"%.2f",value);
    }
    public static String life(int wave){return factor(1.20d,wave);}
    public static String attack(int wave){return factor(1.12d,wave);}
}
