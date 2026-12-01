package fr.moussax.blightedSMP.engine.entities.attachment;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AttachmentRoleTest {
    @Test
    void readsEveryRoleWrittenByTheCurrentAttachmentFormat() {
        for (var role : AttachmentRole.values()) {
            assertEquals(Optional.of(role), AttachmentRole.fromSavedName(role.name()));
        }
    }

    @Test
    void rejectsUnrecognizedSavedRoleNames() {
        for (var name : new String[]{"BODY", "DEPENDENT", "UNKNOWN", ""}) {
            assertEquals(Optional.empty(), AttachmentRole.fromSavedName(name));
        }
    }
}
