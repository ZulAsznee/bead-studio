package com.dishvets.beadstudio.color;

/**
 * Perceptual color difference metrics in CIELAB space.
 */
public final class ColorMetrics {

    private static final double RAD_TO_DEG = 180.0 / Math.PI;
    private static final double DEG_TO_RAD = Math.PI / 180.0;
    private static final double POW_25_7 = Math.pow(25.0, 7);

    private ColorMetrics() {
    }

    /**
     * Computes Euclidean ΔE*76 distance between two CIELAB colors (fast pre-filter / clustering metric).
     *
     * @param c1 first CIELAB color
     * @param c2 second CIELAB color
     * @return Euclidean distance in CIELAB space
     */
    public static double deltaE76(LabColor c1, LabColor c2) {
        double dl = c1.l() - c2.l();
        double da = c1.a() - c2.a();
        double db = c1.b() - c2.b();
        return Math.sqrt(dl * dl + da * da + db * db);
    }

    /**
     * Computes squared Euclidean distance in CIELAB space (avoids sqrt during inner clustering loops).
     *
     * @param c1 first CIELAB color
     * @param c2 second CIELAB color
     * @return squared Euclidean distance in CIELAB space
     */
    public static double deltaE76Squared(LabColor c1, LabColor c2) {
        double dl = c1.l() - c2.l();
        double da = c1.a() - c2.a();
        double db = c1.b() - c2.b();
        return dl * dl + da * da + db * db;
    }

    /**
     * Computes CIEDE2000 (ΔE00) perceptual color difference per Sharma, Wu, Dalal (2005)
     * with standard parametric weights kL = kC = kH = 1.
     *
     * @param c1 first CIELAB color
     * @param c2 second CIELAB color
     * @return perceptual CIEDE2000 color difference
     */
    public static double ciede2000(LabColor c1, LabColor c2) {
        double l1 = c1.l(), a1 = c1.a(), b1 = c1.b();
        double l2 = c2.l(), a2 = c2.a(), b2 = c2.b();

        double c1Mag = Math.hypot(a1, b1);
        double c2Mag = Math.hypot(a2, b2);
        double cBar = 0.5 * (c1Mag + c2Mag);

        double cBar7 = Math.pow(cBar, 7);
        double g = 0.5 * (1.0 - Math.sqrt(cBar7 / (cBar7 + POW_25_7)));

        double a1Prime = (1.0 + g) * a1;
        double a2Prime = (1.0 + g) * a2;

        double c1Prime = Math.hypot(a1Prime, b1);
        double c2Prime = Math.hypot(a2Prime, b2);

        double h1Prime = hueAngleDeg(b1, a1Prime);
        double h2Prime = hueAngleDeg(b2, a2Prime);

        double dLPrime = l2 - l1;
        double dCPrime = c2Prime - c1Prime;

        double dhPrime;
        if (c1Prime * c2Prime == 0.0) {
            dhPrime = 0.0;
        } else {
            double diff = h2Prime - h1Prime;
            if (Math.abs(diff) <= 180.0) {
                dhPrime = diff;
            } else if (diff > 180.0) {
                dhPrime = diff - 360.0;
            } else {
                dhPrime = diff + 360.0;
            }
        }

        double dHPrime = 2.0 * Math.sqrt(c1Prime * c2Prime) * Math.sin((dhPrime * 0.5) * DEG_TO_RAD);

        double lBarPrime = 0.5 * (l1 + l2);
        double cBarPrime = 0.5 * (c1Prime + c2Prime);

        double hBarPrime;
        if (c1Prime * c2Prime == 0.0) {
            hBarPrime = h1Prime + h2Prime;
        } else {
            double sum = h1Prime + h2Prime;
            if (Math.abs(h1Prime - h2Prime) <= 180.0) {
                hBarPrime = 0.5 * sum;
            } else if (sum < 360.0) {
                hBarPrime = 0.5 * (sum + 360.0);
            } else {
                hBarPrime = 0.5 * (sum - 360.0);
            }
        }

        double t = 1.0
                - 0.17 * Math.cos((hBarPrime - 30.0) * DEG_TO_RAD)
                + 0.24 * Math.cos((2.0 * hBarPrime) * DEG_TO_RAD)
                + 0.32 * Math.cos((3.0 * hBarPrime + 6.0) * DEG_TO_RAD)
                - 0.20 * Math.cos((4.0 * hBarPrime - 63.0) * DEG_TO_RAD);

        double dTheta = 30.0 * Math.exp(-Math.pow((hBarPrime - 275.0) / 25.0, 2));
        double cBarPrime7 = Math.pow(cBarPrime, 7);
        double rC = 2.0 * Math.sqrt(cBarPrime7 / (cBarPrime7 + POW_25_7));

        double lMinus50Sq = (lBarPrime - 50.0) * (lBarPrime - 50.0);
        double sL = 1.0 + (0.015 * lMinus50Sq) / Math.sqrt(20.0 + lMinus50Sq);
        double sC = 1.0 + 0.045 * cBarPrime;
        double sH = 1.0 + 0.015 * cBarPrime * t;
        double rT = -Math.sin((2.0 * dTheta) * DEG_TO_RAD) * rC;

        double termL = dLPrime / sL;
        double termC = dCPrime / sC;
        double termH = dHPrime / sH;

        return Math.sqrt(termL * termL + termC * termC + termH * termH + rT * termC * termH);
    }

    private static double hueAngleDeg(double b, double aPrime) {
        if (b == 0.0 && aPrime == 0.0) {
            return 0.0;
        }
        double deg = Math.atan2(b, aPrime) * RAD_TO_DEG;
        return deg >= 0.0 ? deg : deg + 360.0;
    }
}
