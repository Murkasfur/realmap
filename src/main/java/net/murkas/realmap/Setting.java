package net.murkas.realmap;

/** One stored option. Changes apply at once; {@link #save} writes them to disk. */
public interface Setting<T> {
    T get();
    void set(T value);
    void save();
}
