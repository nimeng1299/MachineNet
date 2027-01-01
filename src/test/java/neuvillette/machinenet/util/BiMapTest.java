package neuvillette.machinenet.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BiMapTest {
    private final BiMap<String, Integer> map = new BiMap<>();
    private final BiMap<Integer, String> inverse = map.inverse();

    @Test
    void looksUpPairsInBothDirections() {
        assertNull(map.put("apple", 1));
        assertEquals(1, map.get("apple"));
        assertEquals("apple", inverse.get(1));
        assertSame(map, inverse.inverse());
    }

    @Test
    void replacingAValueReleasesItsOldBinding() {
        map.put("apple", 1);
        assertEquals(1, map.put("apple", 1));
        assertEquals(1, map.put("apple", 2));
        assertNull(inverse.get(1));
        assertEquals("apple", inverse.get(2));
        assertEquals(1, map.size());

        map.put("pear", 1);
        assertEquals("pear", inverse.get(1));
    }

    @Test
    void rejectsConflictsWithoutChangingEitherPair() {
        map.put("apple", 1);
        map.put("pear", 2);
        assertThrows(IllegalArgumentException.class, () -> map.put("apple", 2));
        assertThrows(IllegalArgumentException.class, () -> inverse.put(2, "apple"));
        assertEquals(1, map.get("apple"));
        assertEquals(2, map.get("pear"));
        assertEquals("apple", inverse.get(1));
        assertEquals("pear", inverse.get(2));
    }

    @Test
    void changesThroughInverseAreVisibleImmediately() {
        inverse.put(1, "apple");
        assertEquals(1, map.get("apple"));
        assertEquals("apple", inverse.remove(1));
        assertNull(map.get("apple"));
        assertNull(map.remove("apple"));

        map.put("pear", 2);
        inverse.clear();
        assertTrue(map.isEmpty());
        assertTrue(inverse.isEmpty());
    }

    @Test
    void rejectsNullKeysAndValues() {
        assertThrows(NullPointerException.class, () -> map.put(null, 1));
        assertThrows(NullPointerException.class, () -> map.put("apple", null));
        assertTrue(map.isEmpty());
        assertTrue(inverse.isEmpty());
    }
}
