package com.goodcontent.spicesandseasoning.sauce;

import com.goodcontent.spicesandseasoning.api.SpiceCatalog;
import com.goodcontent.spicesandseasoning.kettle.KettleBatch;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Immutable per-mB concentration: neither splitting fluid nor dividing food duplicates totals. */
public record SauceComposition(Map<String, SauceComposition.Root> roots) {
    private static final long LIMIT = 1_000_000_000_000_000L;
    // Six 64-item physical slots at the absolute registered preparation limit, not live profile values.
    private static final long MAX_BATCH_EQUIVALENTS = 6L * 64 * SpiceCatalog.MAX_PREPARATION_EQUIVALENTS;
    public static final int VERSION = 2;
    public record Fraction(long n, long d) {
        public Fraction {
            if (n < 0 || d <= 0 || n > LIMIT || d > LIMIT) throw new IllegalArgumentException("Unbounded ratio");
            long gcd = BigInteger.valueOf(n).gcd(BigInteger.valueOf(d)).longValueExact();
            n /= gcd; d /= gcd;
        }
        public Fraction add(Fraction other) {
            BigInteger numerator = BigInteger.valueOf(n).multiply(BigInteger.valueOf(other.d))
                    .add(BigInteger.valueOf(other.n).multiply(BigInteger.valueOf(d)));
            BigInteger denominator = BigInteger.valueOf(d).multiply(BigInteger.valueOf(other.d));
            BigInteger gcd = numerator.gcd(denominator);
            return new Fraction(numerator.divide(gcd).longValueExact(), denominator.divide(gcd).longValueExact());
        }
        public Fraction divide(int divisor) {
            if (divisor <= 0) throw new IllegalArgumentException("Volume");
            BigInteger denominator = BigInteger.valueOf(d).multiply(BigInteger.valueOf(divisor));
            BigInteger gcd = BigInteger.valueOf(n).gcd(denominator);
            return new Fraction(BigInteger.valueOf(n).divide(gcd).longValueExact(), denominator.divide(gcd).longValueExact());
        }
        public double value() { return (double)n / d; }
        public static Fraction decimal(double value) {
            if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("Invalid profile value");
            return decimal(BigDecimal.valueOf(value));
        }
        public static Fraction decimal(BigDecimal value) {
            if (value.signum() < 0) throw new IllegalArgumentException("Invalid profile value");
            BigDecimal decimal = value.stripTrailingZeros();
            if (decimal.scale() > 12) throw new IllegalArgumentException("Profile precision exceeds canonical bound");
            BigInteger numerator = decimal.unscaledValue();
            BigInteger denominator = BigInteger.ONE;
            if (decimal.scale() > 0) denominator = BigInteger.TEN.pow(decimal.scale());
            else numerator = numerator.multiply(BigInteger.TEN.pow(-decimal.scale()));
            return new Fraction(numerator.longValueExact(), denominator.longValueExact());
        }
    }
    public record Root(Fraction equivalentPerMb, Fraction potencyAtProduction) {
        public Root {
            Objects.requireNonNull(equivalentPerMb); Objects.requireNonNull(potencyAtProduction);
            if (equivalentPerMb.n() == 0) throw new IllegalArgumentException("Zero root quantity");
            if (potencyAtProduction.n() > SpiceCatalog.MAX_ROOT_POTENCY * potencyAtProduction.d())
                throw new IllegalArgumentException("Captured potency exceeds the production limit");
        }
    }
    public SauceComposition {
        if (roots == null || roots.isEmpty() || roots.size() > 12) throw new IllegalArgumentException("Invalid root count");
        TreeMap<String, Root> ordered = new TreeMap<>();
        roots.forEach((id, root) -> {
            if (!SpiceCatalog.defaultRoots().containsKey(id) || ordered.putIfAbsent(id, Objects.requireNonNull(root)) != null)
                throw new IllegalArgumentException("Invalid root identity");
        });
        // Check the exact sum without forcing it into the per-root wire integer bounds.
        BigInteger n = BigInteger.ZERO, d = BigInteger.ONE;
        for (Root root : ordered.values()) {
            Fraction amount = root.equivalentPerMb();
            BigInteger denominator = BigInteger.valueOf(amount.d());
            n = n.multiply(denominator).add(d.multiply(BigInteger.valueOf(amount.n())));
            d = d.multiply(denominator);
        }
        if (n.multiply(BigInteger.valueOf(KettleBatch.VOLUME)).compareTo(d.multiply(BigInteger.valueOf(MAX_BATCH_EQUIVALENTS))) > 0)
            throw new IllegalArgumentException("Concentration exceeds the physical batch limit");
        roots = Collections.unmodifiableMap(ordered);
    }
    /** Consumes exactly the selected whole ingredients, no inferred recipe or later potency reload. */
    public static SauceComposition of(List<KettleBatch.SlotInput> slots, List<Integer> counts, Map<String, Double> potency) {
        Map<String, Root> result = new TreeMap<>();
        quantities(slots, counts).forEach((id, amount) -> {
            Double strength = potency.get(id);
            if (strength == null) throw new IllegalArgumentException("Missing root potency");
            result.put(id, new Root(amount.divide(KettleBatch.VOLUME), Fraction.decimal(strength)));
        });
        return new SauceComposition(result);
    }
    /** Reconcile paid physical slots with the stored composition, without consulting live potency or rounding it. */
    public boolean matchesPaidSlots(List<KettleBatch.SlotInput> slots) {
        var quantities = quantities(slots, slots.stream().map(KettleBatch.SlotInput::count).toList());
        if (!roots.keySet().equals(quantities.keySet())) return false;
        return quantities.entrySet().stream().allMatch(entry ->
            roots.get(entry.getKey()).equivalentPerMb().equals(entry.getValue().divide(KettleBatch.VOLUME)));
    }
    private static Map<String, Fraction> quantities(List<KettleBatch.SlotInput> slots, List<Integer> counts) {
        if (slots.size() != 6 || counts.size() != 6) throw new IllegalArgumentException("Six-slot plan required");
        Map<String, Fraction> quantity = new TreeMap<>();
        for (int i = 0; i < 6; i++) {
            int used = counts.get(i);
            if (used < 0 || used > slots.get(i).count()) throw new IllegalArgumentException("Invalid debit");
            if (used == 0) continue;
            var slot = slots.get(i);
            Fraction amount = Fraction.decimal(BigDecimal.valueOf(slot.rootEquivalents()).multiply(BigDecimal.valueOf(used)));
            quantity.merge(slot.root(), amount, Fraction::add);
        }
        return quantity;
    }
    public double unitsPerMb() {
        double sum = 0;
        for (Root root : roots.values()) sum += root.equivalentPerMb().value() * root.potencyAtProduction().value();
        if (!Double.isFinite(sum) || sum < 0) throw new IllegalArgumentException("Invalid captured strength");
        return sum;
    }
    public String identity() {
        try {
            StringBuilder canonical = new StringBuilder("composition-v2");
            roots.forEach((id, root) -> canonical.append('|').append(id).append(':')
                    .append(root.equivalentPerMb().n()).append('/').append(root.equivalentPerMb().d())
                    .append(':').append(root.potencyAtProduction().n()).append('/').append(root.potencyAtProduction().d()));
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
            return "mix_" + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag(); tag.putInt("v", VERSION);
        ListTag values = new ListTag();
        roots.forEach((id, root) -> {
            CompoundTag value = new CompoundTag(); value.putString("id", id);
            value.putLong("n", root.equivalentPerMb().n()); value.putLong("d", root.equivalentPerMb().d());
            value.putLong("pn", root.potencyAtProduction().n()); value.putLong("pd", root.potencyAtProduction().d());
            values.add(value);
        });
        tag.put("roots", values); return tag;
    }
    public static Optional<SauceComposition> read(CompoundTag tag) {
        if (!tag.getAllKeys().equals(Set.of("v", "roots")) || !tag.contains("v", Tag.TAG_INT) || tag.getInt("v") != VERSION
                || !tag.contains("roots", Tag.TAG_LIST)) return Optional.empty();
        ListTag values = tag.getList("roots", Tag.TAG_COMPOUND);
        if (values.isEmpty() || values.size() > 12) return Optional.empty();
        Map<String, Root> roots = new TreeMap<>();
        try {
            for (Tag raw : values) {
                if (!(raw instanceof CompoundTag entry) || !entry.getAllKeys().equals(Set.of("id", "n", "d", "pn", "pd"))
                        || !entry.contains("id", Tag.TAG_STRING) || entry.getString("id").length() > 64 ||
                    !entry.contains("n", Tag.TAG_LONG) || !entry.contains("d", Tag.TAG_LONG) ||
                    !entry.contains("pn", Tag.TAG_LONG) || !entry.contains("pd", Tag.TAG_LONG)) return Optional.empty();
                if (roots.putIfAbsent(entry.getString("id"), new Root(
                    new Fraction(entry.getLong("n"), entry.getLong("d")),
                    new Fraction(entry.getLong("pn"), entry.getLong("pd")))) != null) return Optional.empty();
            }
            return Optional.of(new SauceComposition(roots));
        } catch (IllegalArgumentException | ArithmeticException invalid) { return Optional.empty(); }
    }
}
