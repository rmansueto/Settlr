import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Deterministic synthetic dataset generator for Settlr demos and accuracy tests.
 *
 * <p>Run from repository root: {@code java tools/generate-fake-data/GenerateFakeData.java}
 */
public class GenerateFakeData {

  private static final long SEED = 20261101L;
  private static final Instant BASE_DATE = Instant.parse("2026-11-01T08:00:00Z");
  private static final DateTimeFormatter ISO_UTC =
      DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC);

  private static final String[] FIRST_NAMES = {
    "Juan", "Maria", "Carlo", "Liza", "Paolo", "Camille", "Marco", "Nina",
    "Elena", "Miguel", "Rosa", "Ramon", "Ana", "Gabriel", "Katrina", "Mateo",
    "Sofia", "Rafael", "Patricia", "Angelo", "Bianca", "Diego", "Teresita", "Victor",
    "Clarisse"
  };

  private static final String[] LAST_NAMES = {
    "Dela Cruz", "Santos", "Mendoza", "Villanueva", "Dizon", "Soriano", "Mercado", "Pascual",
    "Navarro", "Torres", "Aquino", "Bautista", "Reyes", "Flores", "Ramos", "Castillo",
    "Velasco", "Guzman", "Domingo", "Pangilinan", "Salazar", "Alvarez", "Ocampo", "Aguilar",
    "Lim"
  };

  private static final String[] ALT_FIRST_NAMES = {
    "Jose", "Marisol", "Carlos", "Lorna", "Pedro", "Carla", "Martin", "Nora",
    "Elaine", "Manuel", "Rosario", "Roberto", "Andrea", "Gregorio", "Karen", "Marcos",
    "Sonia", "Rodrigo", "Paula", "Antonio", "Bea", "Danilo", "Teresa", "Vicente",
    "Claire"
  };

  private static final String[] CHANNELS = {"GCash", "Maya", "Bank"};

  record OrderRow(
      String orderId,
      String orderDate,
      String amount,
      String buyerName,
      String expectedReference,
      String expectedStatus,
      String scenario) {}

  record PaymentRow(
      String paymentDate,
      String amount,
      String reference,
      String senderName,
      String channel,
      String expectedStatus,
      String scenario) {}

  public static void main(String[] args) throws IOException {
    Path outDir =
        args.length > 0 ? Path.of(args[0]) : Path.of("tools", "generate-fake-data", "sample-data");
    Files.createDirectories(outDir);

    Random rng = new Random(SEED);
    List<OrderRow> orders = new ArrayList<>();
    List<PaymentRow> payments = new ArrayList<>();
    List<PaymentRow> cleanPaymentsForDuplicates = new ArrayList<>();

    int orderSeq = 1001;
    int refSeq = 100001;

    // 1. 225 clean matches (reference present, exact amount, within 3-day window)
    for (int i = 0; i < 225; i++) {
      String orderId = "ORD-" + (orderSeq++);
      String ref = "TXN-" + (refSeq++);
      String buyer = randomName(rng);
      long centavos = randomAmountCentavos(rng);
      Instant orderTime = randomOrderTime(rng);
      Instant payTime = orderTime.plus(5 + rng.nextInt(2800), ChronoUnit.MINUTES);
      String channel = CHANNELS[rng.nextInt(CHANNELS.length)];

      orders.add(
          new OrderRow(
              orderId,
              ISO_UTC.format(orderTime),
              formatMoney(centavos, rng),
              buyer,
              ref,
              "MATCHED",
              "clean_reference_match"));

      String payRef = rng.nextBoolean() ? ref : ref.toLowerCase().replace("-", " ");
      PaymentRow payment =
          new PaymentRow(
              ISO_UTC.format(payTime),
              formatMoney(centavos, rng),
              payRef,
              varyNameSlightly(buyer, rng),
              channel,
              "MATCHED",
              "clean_reference_match");
      payments.add(payment);
      if (cleanPaymentsForDuplicates.size() < 15) {
        cleanPaymentsForDuplicates.add(payment);
      }
    }

    // 2. 30 matches with no reference (name + amount + date only; name variations & mild typos)
    for (int i = 0; i < 30; i++) {
      String orderId = "ORD-" + (orderSeq++);
      String buyer = randomName(rng);
      long centavos = randomAmountCentavos(rng) + 250L; // distinct centavo ending to reduce collisions
      Instant orderTime = randomOrderTime(rng);
      Instant payTime = orderTime.plus(10 + rng.nextInt(2000), ChronoUnit.MINUTES);
      String channel = CHANNELS[rng.nextInt(CHANNELS.length)];

      String senderName;
      String scenario;
      if (i < 10) {
        senderName = buyer;
        scenario = "no_ref_exact_name";
      } else if (i < 20) {
        senderName = reorderWithHonorific(buyer, rng);
        scenario = "no_ref_name_variation";
      } else {
        senderName = introduceMildTypo(buyer);
        scenario = "no_ref_mild_typo";
      }

      orders.add(
          new OrderRow(
              orderId,
              ISO_UTC.format(orderTime),
              formatMoney(centavos, rng),
              buyer,
              "",
              "MATCHED",
              scenario));
      payments.add(
          new PaymentRow(
              ISO_UTC.format(payTime),
              formatMoney(centavos, rng),
              "",
              senderName,
              channel,
              "MATCHED",
              scenario));
    }

    // 3. 10 weak matches (NEEDS_REVIEW: different first name same surname, or missing sender name)
    for (int i = 0; i < 10; i++) {
      String orderId = "ORD-" + (orderSeq++);
      int firstIdx = rng.nextInt(FIRST_NAMES.length);
      int lastIdx = rng.nextInt(LAST_NAMES.length);
      String buyer = FIRST_NAMES[firstIdx] + " " + LAST_NAMES[lastIdx];
      long centavos = 110_000L + i * 3_500L + 15L;
      Instant orderTime = BASE_DATE.plus(i, ChronoUnit.DAYS);
      Instant payTime = orderTime.plus(2, ChronoUnit.HOURS);
      String channel = CHANNELS[rng.nextInt(CHANNELS.length)];

      String sender = (i < 5) ? "" : ALT_FIRST_NAMES[firstIdx] + " " + LAST_NAMES[lastIdx];
      String scenario = (i < 5) ? "weak_missing_sender" : "weak_partial_name";

      orders.add(
          new OrderRow(
              orderId,
              ISO_UTC.format(orderTime),
              formatMoney(centavos, rng),
              buyer,
              "",
              "NEEDS_REVIEW",
              scenario));
      payments.add(
          new PaymentRow(
              ISO_UTC.format(payTime),
              formatMoney(centavos, rng),
              "",
              sender,
              channel,
              "NEEDS_REVIEW",
              scenario));
    }

    // 4. 15 underpaid / overpaid (AMOUNT_MISMATCH)
    for (int i = 0; i < 15; i++) {
      String orderId = "ORD-" + (orderSeq++);
      String ref = "TXN-" + (refSeq++);
      String buyer = randomName(rng);
      long expected = randomAmountCentavos(rng);
      long delta = (1 + rng.nextInt(15)) * 1_000L; // ₱10.00 to ₱150.00
      long received = (i < 8) ? Math.max(5_000L, expected - delta) : expected + delta;
      if (received == expected) {
        received = expected + 5_000L;
      }
      Instant orderTime = randomOrderTime(rng);
      Instant payTime = orderTime.plus(30 + rng.nextInt(1000), ChronoUnit.MINUTES);
      String channel = CHANNELS[rng.nextInt(CHANNELS.length)];
      String scenario = (received < expected) ? "underpaid" : "overpaid";

      orders.add(
          new OrderRow(
              orderId,
              ISO_UTC.format(orderTime),
              formatMoney(expected, rng),
              buyer,
              ref,
              "AMOUNT_MISMATCH",
              scenario));
      payments.add(
          new PaymentRow(
              ISO_UTC.format(payTime),
              formatMoney(received, rng),
              ref,
              buyer,
              channel,
              "AMOUNT_MISMATCH",
              scenario));
    }

    // 5. 15 unpaid orders (UNPAID_ORDER)
    for (int i = 0; i < 15; i++) {
      String orderId = "ORD-" + (orderSeq++);
      String buyer = randomName(rng);
      long centavos = 200_000L + i * 2_700L + 33L;
      Instant orderTime = randomOrderTime(rng);
      orders.add(
          new OrderRow(
              orderId,
              ISO_UTC.format(orderTime),
              formatMoney(centavos, rng),
              buyer,
              "TXN-" + (refSeq++),
              "UNPAID_ORDER",
              "unpaid_order"));
    }

    // 6. 5 payments outside date window (order -> UNPAID_ORDER, payment -> UNKNOWN_PAYMENT)
    for (int i = 0; i < 5; i++) {
      String orderId = "ORD-" + (orderSeq++);
      String buyer = randomName(rng);
      long centavos = 300_000L + i * 4_100L + 77L;
      Instant orderTime = BASE_DATE.plus(i * 2L, ChronoUnit.DAYS);
      Instant latePayTime = orderTime.plus(5 + rng.nextInt(3), ChronoUnit.DAYS);
      String channel = CHANNELS[rng.nextInt(CHANNELS.length)];

      orders.add(
          new OrderRow(
              orderId,
              ISO_UTC.format(orderTime),
              formatMoney(centavos, rng),
              buyer,
              "",
              "UNPAID_ORDER",
              "outside_date_window"));
      payments.add(
          new PaymentRow(
              ISO_UTC.format(latePayTime),
              formatMoney(centavos, rng),
              "",
              buyer,
              channel,
              "UNKNOWN_PAYMENT",
              "outside_date_window"));
    }

    // 7. 15 duplicate payments (DUPLICATE_PAYMENT)
    for (PaymentRow orig : cleanPaymentsForDuplicates) {
      Instant origTime = Instant.parse(orig.paymentDate());
      Instant dupTime = origTime.plus(15 + rng.nextInt(300), ChronoUnit.MINUTES);
      payments.add(
          new PaymentRow(
              ISO_UTC.format(dupTime),
              orig.amount(),
              orig.reference().toUpperCase(),
              orig.senderName(),
              orig.channel(),
              "DUPLICATE_PAYMENT",
              "duplicate_payment"));
    }

    // 8. 15 unknown payments (UNKNOWN_PAYMENT)
    for (int i = 0; i < 15; i++) {
      String sender = randomName(rng);
      long centavos = 400_000L + i * 3_100L + 99L;
      Instant payTime = randomOrderTime(rng).plus(1, ChronoUnit.HOURS);
      String channel = CHANNELS[rng.nextInt(CHANNELS.length)];
      payments.add(
          new PaymentRow(
              ISO_UTC.format(payTime),
              formatMoney(centavos, rng),
              "UNK-" + (500001 + i),
              sender,
              channel,
              "UNKNOWN_PAYMENT",
              "unknown_payment"));
    }

    Collections.shuffle(orders, rng);
    Collections.shuffle(payments, rng);

    writeCsv(
        outDir.resolve("orders.csv"),
        "order_id,order_date,amount,buyer_name,expected_reference",
        orders.stream()
            .map(
                o ->
                    csvLine(
                        o.orderId(),
                        o.orderDate(),
                        o.amount(),
                        o.buyerName(),
                        o.expectedReference()))
            .toList());

    writeCsv(
        outDir.resolve("payments.csv"),
        "payment_date,amount,reference,sender_name,channel",
        payments.stream()
            .map(
                p ->
                    csvLine(
                        p.paymentDate(), p.amount(), p.reference(), p.senderName(), p.channel()))
            .toList());

    List<String> truthRows = new ArrayList<>();
    for (int i = 0; i < orders.size(); i++) {
      OrderRow o = orders.get(i);
      truthRows.add(
          csvLine("ORDER", String.valueOf(i + 1), o.orderId(), o.expectedStatus(), o.scenario()));
    }
    for (int j = 0; j < payments.size(); j++) {
      PaymentRow p = payments.get(j);
      truthRows.add(
          csvLine(
              "PAYMENT",
              String.valueOf(j + 1),
              p.reference().isEmpty() ? p.senderName() : p.reference(),
              p.expectedStatus(),
              p.scenario()));
    }

    writeCsv(
        outDir.resolve("ground_truth.csv"),
        "entity_type,row_number,identifier,expected_status,scenario",
        truthRows);

    System.out.printf(
        "Generated %d orders, %d payments, and %d ground-truth rows in %s%n",
        orders.size(), payments.size(), truthRows.size(), outDir.toAbsolutePath());
  }

  private static String randomName(Random rng) {
    return FIRST_NAMES[rng.nextInt(FIRST_NAMES.length)]
        + " "
        + LAST_NAMES[rng.nextInt(LAST_NAMES.length)];
  }

  private static long randomAmountCentavos(Random rng) {
    return 15_000L + rng.nextInt(960) * 500L;
  }

  private static Instant randomOrderTime(Random rng) {
    long dayOffset = rng.nextInt(14);
    long minuteOffset = rng.nextInt(720);
    return BASE_DATE.plus(dayOffset, ChronoUnit.DAYS).plus(minuteOffset, ChronoUnit.MINUTES);
  }

  private static String varyNameSlightly(String name, Random rng) {
    int choice = rng.nextInt(3);
    if (choice == 0) {
      return name;
    }
    if (choice == 1) {
      return reorderWithHonorific(name, rng);
    }
    return name.toUpperCase();
  }

  private static String reorderWithHonorific(String name, Random rng) {
    int space = name.indexOf(' ');
    String first = name.substring(0, space);
    String last = name.substring(space + 1);
    return rng.nextBoolean() ? last + ", " + first : "Mr. " + first + " " + last;
  }

  private static String introduceMildTypo(String name) {
    // Drop one interior vowel from the surname so Jaro-Winkler stays >= 0.85
    int space = name.indexOf(' ');
    String first = name.substring(0, space);
    String last = name.substring(space + 1);
    for (int i = 1; i < last.length() - 1; i++) {
      char c = Character.toLowerCase(last.charAt(i));
      if (c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u') {
        return first + " " + last.substring(0, i) + last.substring(i + 1);
      }
    }
    return first + " " + last.substring(0, last.length() - 1);
  }

  private static String formatMoney(long centavos, Random rng) {
    long pesos = centavos / 100;
    long cents = centavos % 100;
    String plain = String.format("%d.%02d", pesos, cents);
    if (rng.nextInt(4) == 0) {
      return String.format("₱%,d.%02d", pesos, cents);
    }
    return plain;
  }

  private static String csvLine(String... fields) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < fields.length; i++) {
      if (i > 0) {
        sb.append(',');
      }
      String val = fields[i] == null ? "" : fields[i];
      if (val.contains(",") || val.contains("\"") || val.contains("\n")) {
        sb.append('"').append(val.replace("\"", "\"\"")).append('"');
      } else {
        sb.append(val);
      }
    }
    return sb.toString();
  }

  private static void writeCsv(Path path, String header, List<String> lines) throws IOException {
    List<String> all = new ArrayList<>(lines.size() + 1);
    all.add(header);
    all.addAll(lines);
    Files.write(path, all, StandardCharsets.UTF_8);
  }
}
