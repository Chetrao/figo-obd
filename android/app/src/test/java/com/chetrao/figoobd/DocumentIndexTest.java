package com.chetrao.figoobd;

import java.util.List;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class DocumentIndexTest {
    private final DocumentIndex index = DocumentIndex.INSTANCE;
    @Test public void crossReferencesGuideAndBill() {
        List<Passage> hits = index.search(index.getSample(), "Was the air cleaner element replaced?");
        assertEquals(2, hits.size());
        assertTrue(hits.stream().anyMatch(x -> x.getText().contains("62,000")));
        assertTrue(hits.stream().anyMatch(x -> x.getSource().startsWith("Sample guide")));
    }
    @Test public void emptyAndUnrelatedQuestionsHaveNoAnswer() {
        assertTrue(index.search(index.getSample(), "When was my last service?").isEmpty());
        assertTrue(index.search(index.getSample(), "Which brake pads?").isEmpty());
        assertTrue(index.search(index.getSample(), "cabin air filter").isEmpty());
    }
    @Test public void isolatesPagesAndSkipsUnmatchedInput() throws org.json.JSONException {
        Source source = new Source("Bill 2", List.of("", "irrelevant private information", "Gear oil inspected"));
        List<Passage> hits = index.search(List.of(Source.Companion.from(source.json())), "gear oil");
        assertEquals("Bill 2 · p. 3", hits.get(0).getSource());
        Exchange result = new Exchange("gear oil", hits, "");
        assertFalse(result.payload().contains("private"));
        assertFalse(result.payload().contains("62,000"));
        assertEquals("D1", new JSONObject(result.payload()).getJSONArray("guides").getJSONObject(0).getString("id"));
        assertEquals("Inspected [D1]", result.checked("Inspected [D1]"));
        assertTrue(result.checked("Inspected [D2]").contains("did not cite"));
        assertTrue(result.checked("Unverified").contains("did not cite"));
    }
}
