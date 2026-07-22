import java.io.*;
import java.util.*;

/**
 * Turns a sequence dataset in SPMF format into the quantitative database the miner reads.
 *
 * SPMF datasets carry sequence structure but no utilities, so internal quantities and
 * external unit profits are generated here, following the procedure common to the HUSPM
 * literature.
 *
 * Input, one sequence per line:
 *   "item1 item2 -1 item3 -1 -2"   with -1 ending an event and -2 ending the sequence.
 *
 * Output, two files named after the input:
 *   NAME_seq.txt   "item1[q1] item2[q2] -1 item3[q3] -1 -2"
 *                  quantity q: 70% in [1,2], 20% in [3,5], 10% in [6,10]
 *   NAME_eui.txt   "itemID:profit"
 *                  profit: exp(N(2.5, 1.0)) rounded and clamped to [1, 1000], so most
 *                  items are worth a few tens and a few are worth several hundred
 *
 * Each input file is converted with a generator seeded from the same constant, and the
 * generator is created per file rather than shared across a batch. Converting one file
 * therefore gives the same output whether it is converted alone or together with others,
 * which is what makes a reported experiment reproducible from the raw SPMF data.
 *
 * Usage:
 *   java -cp out SPMF_Converter                      # converts the huspm-datasets release set
 *   java -cp out SPMF_Converter FIFA.txt SIGN.txt    # converts the files listed
 *

 * Output names follow the input name, so the raw file must be saved under the name the
 * dataset is published as: SPMF ships BMS1 as "BMS1_SPMF.txt", which has to be saved as
 * "BMS1.txt" for the output to match the released BMS1_seq.txt and BMS1_eui.txt.
 *
 * Files are read from and written to the "datasets" directory. The output prefix is the
 * input file name without its extension, so FIFA.txt yields FIFA_seq.txt and FIFA_eui.txt.
 */
public class SPMF_Converter {

    private static final long SEED = 42;
    private static final String DATA_DIR = "datasets";

    /** The datasets of the huspm-datasets release; any SPMF sequence file works as an argument. */
    private static final String[] DEFAULT_INPUTS = {
            "SIGN.txt", "LEVIATHAN.txt", "FIFA.txt", "BIBLE.txt", "C8T1S5I8N5K.txt",
            "BMS1.txt", "KOSARAK.txt", "ONLINE_RETAIL_II_ALL.txt"
    };

    public static void main(String[] args) {
        String[] inputs = args.length > 0 ? args : DEFAULT_INPUTS;
        new File(DATA_DIR).mkdirs();

        System.out.println("Converting " + inputs.length + " file(s), seed " + SEED);
        for (String fileName : inputs) {
            convert(new File(DATA_DIR, fileName), fileName);
        }
    }

    /** Converts one SPMF file into its _seq and _eui counterparts. */
    private static void convert(File inputFile, String originalName) {
        if (!inputFile.exists()) {
            System.err.println("  not found: " + inputFile.getAbsolutePath());
            return;
        }

        // A fresh generator per file keeps each conversion independent of the batch it ran in.
        Random random = new Random(SEED);

        String baseName = originalName.replaceAll("\\.txt$", "");
        String seqOut = DATA_DIR + File.separator + baseName + "_seq.txt";
        String euiOut = DATA_DIR + File.separator + baseName + "_eui.txt";
        Set<Integer> items = new TreeSet<>();

        try (BufferedReader br = new BufferedReader(new FileReader(inputFile));
             BufferedWriter bw = new BufferedWriter(new FileWriter(seqOut))) {

            String line;
            while ((line = br.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("@")) continue;

                for (String token : line.trim().split("\\s+")) {
                    int id;
                    try {
                        id = Integer.parseInt(token);
                    } catch (NumberFormatException e) {
                        continue; // not a number, and SPMF files occasionally carry stray tokens
                    }
                    if (id >= 0) {
                        bw.write(id + "[" + quantity(random) + "] ");
                        items.add(id);
                    } else {
                        bw.write(id + " "); // -1 ends an event, -2 ends the sequence
                    }
                }
                bw.write("\n");
            }

            writeExternalUtilities(euiOut, items, random);
            System.out.println("  " + originalName + " -> " + baseName + "_seq.txt, "
                    + baseName + "_eui.txt (" + items.size() + " distinct items)");

        } catch (IOException e) {
            System.err.println("  failed on " + originalName + ": " + e.getMessage());
        }
    }

    /** Internal utility: 70% of purchases are small, 20% medium, 10% large. */
    private static int quantity(Random random) {
        int r = random.nextInt(100);
        if (r < 70) return random.nextInt(2) + 1;
        if (r < 90) return random.nextInt(3) + 3;
        return random.nextInt(5) + 6;
    }

    /**
     * External utility: a log-normal profit per item. The heavy tail matters, because a
     * uniform profit would make total utility track support and hide the difference
     * between frequent patterns and profitable ones.
     */
    private static void writeExternalUtilities(String outputPath, Set<Integer> items, Random random)
            throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(outputPath))) {
            writer.write("# itemID:profit, log-normal, seed " + SEED + "\n");
            for (int id : items) {
                double value = Math.exp(random.nextGaussian() * 1.0 + 2.5);
                long profit = Math.round(Math.max(1, Math.min(1000, value)));
                writer.write(id + ":" + profit + "\n");
            }
        }
    }
}
