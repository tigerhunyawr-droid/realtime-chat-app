package com.taimoor.chat.dto;

import com.taimoor.chat.model.MemberRole;
import com.taimoor.chat.model.RoomMember;
import java.time.Instant;
import java.util.UUID;

public record MemberResponse(UUID id, String username, String displayName,
                             String colour, MemberRole role, Instant joinedAt) {
    public static MemberResponse from(RoomMember member) {
        return new MemberResponse(member.getId(), member.getUser().getUsername(),
                member.getUser().getDisplayName(), member.getUser().getColour(),
                member.getRole(), member.getJoinedAt());
    }
}
