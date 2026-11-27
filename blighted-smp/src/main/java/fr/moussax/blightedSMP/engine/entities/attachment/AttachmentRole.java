package fr.moussax.blightedSMP.engine.entities.attachment;

/**
 * Determines how an attachment moves and whether damage to it is routed to its owner.
 */
enum AttachmentRole {

    /**
     * A display that rides the owner or follows an owner-relative placement.
     */
    VISUAL,

    /**
     * An owner-relative target whose damage is redirected to the owner.
     */
    HITBOX,

    /**
     * A companion that moves independently and is removed during owner cleanup.
     */
    SUBORDINATE;

    static AttachmentRole fromSavedName(String name) {
        for (var role : values()) {
            if (role.name().equals(name)) return role;
        }
        return SUBORDINATE;
    }
}
