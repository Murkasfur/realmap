package net.murkas.realmap.neoforge;

import net.murkas.realmap.Config;
import net.murkas.realmap.Setting;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Keeps the options in config/realmap-client.toml. */
final class NeoForgeStore implements Config.Store {
    private record Value<T>(ModConfigSpec.ConfigValue<T> spec) implements Setting<T> {
        @Override public T get() { return spec.get(); }
        @Override public void set(T value) { spec.set(value); }
        @Override public void save() { spec.save(); }
    }

    private final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

    @Override public Setting<Boolean> flag(String name, boolean def, String comment) {
        return new Value<>(builder.comment(comment).define(name, def));
    }

    @Override public Setting<Integer> number(String name, int def, int min, int max, String comment) {
        return new Value<>(builder.comment(comment).defineInRange(name, def, min, max));
    }

    @Override public Setting<Double> decimal(String name, double def, double min, double max, String comment) {
        return new Value<>(builder.comment(comment).defineInRange(name, def, min, max));
    }

    @Override public Setting<String> text(String name, String def, String comment) {
        return new Value<>(builder.comment(comment).define(name, def));
    }

    @Override public <E extends Enum<E>> Setting<E> choice(String name, E def, String comment) {
        return new Value<>(builder.comment(comment).defineEnum(name, def));
    }

    ModConfigSpec build() { return builder.build(); }
}
