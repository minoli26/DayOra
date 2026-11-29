package com.dayora.finance.shared.repository;

import com.dayora.finance.shared.domain.GroupMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GroupMemberRepository extends JpaRepository<GroupMember, UUID> {

    List<GroupMember> findByGroupIdOrderByCreatedAtAsc(UUID groupId);

    List<GroupMember> findByUserIdAndStatus(UUID userId, GroupMember.Status status);

    Optional<GroupMember> findByGroupIdAndUserId(UUID groupId, UUID userId);

    Optional<GroupMember> findByGroupIdAndInvitedEmail(UUID groupId, String invitedEmail);

    @Query("""
            select m from GroupMember m
            where m.status = com.dayora.finance.shared.domain.GroupMember.Status.INVITED
              and (m.userId = :userId or m.invitedEmail = :email)
            """)
    List<GroupMember> pendingInvites(UUID userId, String email);
}
