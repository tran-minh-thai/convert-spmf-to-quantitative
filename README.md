# convert-spmf-to-quantitative

Turns a sequence dataset in [SPMF](https://www.philippe-fournier-viger.com/spmf/) format into the
quantitative database that high utility pattern miners read.

SPMF datasets carry sequence structure but no utilities, so internal quantities and external unit
profits are generated here, following the procedure common to the HUSPM literature. This is the
single place that generation lives; the datasets it produces are published in
[huspm-datasets](https://github.com/tran-minh-thai/huspm-datasets).

## Use

```bash
javac -encoding UTF-8 -d out src/SPMF_Converter.java

mkdir -p datasets                       # put the raw SPMF .txt files here
java -cp out SPMF_Converter             # the huspm-datasets release set
java -cp out SPMF_Converter FIFA.txt    # or just the files you name
```

Output goes next to the input, named after it: `FIFA.txt` yields `FIFA_seq.txt` and `FIFA_eui.txt`.

```
NAME_seq.txt   item[quantity] item[quantity] -1 item[quantity] -1 -2
               -1 ends an event, -2 ends the sequence

NAME_eui.txt   itemID:profit
               one line per item, comment lines start with #
```

## Generation parameters

| | |
|---|---|
| Seed | 42 |
| Internal quantity | 70% in [1,2], 20% in [3,5], 10% in [6,10] |
| External profit | log-normal, `exp(N(2.5, 1.0))`, rounded, clamped to [1, 1000] |

The profit distribution is heavy-tailed on purpose. A uniform profit would make total utility track
support, which hides the very difference between frequent patterns and profitable ones that these
miners exist to find.

## The generator is seeded per file, not per batch

This is the property that makes a published experiment reproducible, and it is easy to lose.

A single generator shared across a run gives each file whatever numbers happen to come next in the
stream, so the output depends on which files were converted before it and in what order — an
ordering that is recorded nowhere and is nobody's idea of a parameter. Converting the same raw file
in a different batch then silently produces different utilities, and therefore different results
from the same published thresholds.

Here a fresh `Random(42)` is created inside the per-file routine, so a given raw file converts to
the same bytes whether it is converted alone or alongside seven others.

Earlier copies of this file held the generator as a `static final` field. If you find one of those
in another project, it is the old version: it writes an `_eui` header reading
`# ItemID:Profit (Log-Normal Distribution seed=42)` rather than
`# itemID:profit, log-normal, seed 42`, and it does not reproduce the published releases.

## Reproducing a published release

Every file of `huspm-datasets` `v1.1-seed42-lognormal` is reproducible from the raw SPMF inputs with
this converter, which is what makes those datasets auditable rather than something to take on trust:

```bash
java -cp out SPMF_Converter
shasum -a 256 -c MANIFEST.sha256        # MANIFEST.sha256 from the huspm-datasets repository
```

One naming detail: output names follow the input name, so a raw file has to be saved under the name
the dataset is published as. SPMF ships BMS1 as `BMS1_SPMF.txt`, which must be saved as `BMS1.txt`
for the output to match the released `BMS1_seq.txt` and `BMS1_eui.txt`.

## Datasets are not kept here

Neither the raw SPMF files nor the converted ones are tracked in this repository. Download the raw
files from SPMF, and take the converted databases from the `huspm-datasets` releases. Keeping data
out of the code repository is what stops several studies from drifting onto slightly different
copies of the same dataset.

## License

MIT, see `LICENSE`. The SPMF datasets themselves are not redistributed here and keep their own
terms.
