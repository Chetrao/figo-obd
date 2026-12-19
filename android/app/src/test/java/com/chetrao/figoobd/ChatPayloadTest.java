package com.chetrao.figoobd;

import java.util.List;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class ChatPayloadTest {
    @Test public void noDocumentsUsesLabelledGuidance() {
        OwnerTurn t = OwnerChatKt.chatTurn("Running hot", List.of(), "", "", false);
        assertTrue(t.getGeneral());
        assertTrue(t.payload().contains("Cooling trend"));
        assertFalse(t.payload().contains("earlierQuestion"));
        assertFalse(t.payload().contains("62,000"));
    }
    @Test public void noInventedSourcesForMismatchedManualOrEmptyDemo() {
        assertTrue(OwnerChatKt.chatTurn("Oil", List.of(), "Wrong year", "", false).getExchange().getMatches().isEmpty());
        assertTrue(OwnerChatKt.chatTurn("Oil", List.of(), "", "", true).getExchange().getMatches().isEmpty());
    }
    @Test public void followupIncludesOnlyLinkedQuestionAndSelectedPassages() throws Exception {
        OwnerTurn t = OwnerChatKt.chatTurn("When?", List.of(new Passage("Bill", "Air filter", 1.0)), "", "Which filter?", false);
        JSONObject body = new JSONObject(t.payload());
        assertEquals("Which filter?", body.getString("earlierQuestion"));
        assertEquals("When?", body.getString("question"));
        assertEquals(1, body.getJSONArray("guides").length());
        assertFalse(body.has("scope"));
    }
}
