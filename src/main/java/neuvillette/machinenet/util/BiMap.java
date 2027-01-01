package neuvillette.machinenet.util;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;

/** 键和值都唯一且不能为 null 的双向映射。两个方向的查询平均耗时均为 O(1)。 */
public final class BiMap<K, V> {
    private final Map<K, V> entries = new HashMap<>();
    private final BiMap<V, K> inverse;

    public BiMap() {
        inverse = new BiMap<>(this);
    }

    private BiMap(BiMap<V, K> inverse) {
        this.inverse = inverse;
    }

    /** 返回共享数据的反向视图，从任一方向修改都会同步到另一侧。 */
    public BiMap<V, K> inverse() {
        return inverse;
    }

    @Nullable
    public V get(K key) {
        return entries.get(key);
    }

    public void forEach(BiConsumer<? super K, ? super V> action) {
        entries.forEach(action);
    }

    /**
     * 新增或更新映射，返回旧值。键原先不存在时返回 null。
     *
     * @throws IllegalArgumentException 如果该值已与其他键绑定
     */
    @Nullable
    public V put(K key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");

        V previous = entries.get(key);
        if (value.equals(previous)) {
            return previous;
        }
        if (inverse.entries.containsKey(value)) {
            throw new IllegalArgumentException("Value already bound to another key: " + value);
        }

        if (previous != null) {
            inverse.entries.remove(previous);
        }
        entries.put(key, value);
        inverse.entries.put(value, key);
        return previous;
    }

    @Nullable
    public V remove(K key) {
        V previous = entries.remove(key);
        if (previous != null) {
            inverse.entries.remove(previous);
        }
        return previous;
    }

    public int size() {
        return entries.size();
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public void clear() {
        entries.clear();
        inverse.entries.clear();
    }
}
