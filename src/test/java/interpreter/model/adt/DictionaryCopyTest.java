package interpreter.model.adt;

import interpreter.exceptions.ADTException;
import interpreter.model.type.IntType;
import interpreter.model.value.IValue;
import interpreter.model.value.IntValue;
import interpreter.model.value.RefValue;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DictionaryCopyTest {
    @Test
    void copyingAnEmptyDictionaryCreatesAnIndependentDictionary() {
        IDictionary<String, IValue> original = new MyDictionary<>();

        IDictionary<String, IValue> copy = original.copy();

        assertNotSame(original, copy);
        assertTrue(copy.toMap().isEmpty());
        copy.put("v", new IntValue(10));
        assertFalse(original.isDefined("v"));
    }

    @Test
    void copyPreservesEntriesAndCanShareImmutableValues() throws ADTException {
        IDictionary<String, IValue> original = new MyDictionary<>();
        var reference = new RefValue(1, new IntType());
        original.put("v", new IntValue(10));
        original.put("a", reference);

        IDictionary<String, IValue> copy = original.copy();

        assertNotSame(original, copy);
        assertEquals(original.toMap(), copy.toMap());
        assertSame(reference, copy.lookup("a"));
    }

    @Test
    void updatingAddingAndRemovingEntriesDoesNotAffectTheOtherDictionary() throws ADTException {
        IDictionary<String, IValue> original = new MyDictionary<>();
        original.put("v", new IntValue(10));
        original.put("a", new RefValue(1, new IntType()));
        IDictionary<String, IValue> copy = original.copy();

        copy.update("v", new IntValue(32));
        copy.remove("a");
        copy.put("childOnly", new IntValue(5));

        assertEquals(new IntValue(10), original.lookup("v"));
        assertTrue(original.isDefined("a"));
        assertFalse(original.isDefined("childOnly"));

        original.update("v", new IntValue(20));
        original.put("parentOnly", new IntValue(7));

        assertEquals(new IntValue(32), copy.lookup("v"));
        assertFalse(copy.isDefined("parentOnly"));
    }
}
