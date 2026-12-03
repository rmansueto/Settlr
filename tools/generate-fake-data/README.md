# Synthetic Data Generator

Generates deterministic synthetic CSV datasets (`orders.csv`, `payments.csv`, and `ground_truth.csv`) using a fixed random seed (`20261101`) and Filipino-style fake names.

## Run

From the repository root:

```bash
java tools/generate-fake-data/GenerateFakeData.java
```

Output is written to `tools/generate-fake-data/sample-data/`.
