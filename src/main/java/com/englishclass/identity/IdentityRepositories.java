package com.englishclass.identity;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {
    Optional<UserAccount> findByNormalizedEmail(String normalizedEmail);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserAccount u where u.id = :id")
    Optional<UserAccount> lock(UUID id);

    @Query(value = """
            select count(distinct u.id) from users u
            join user_roles ur on ur.user_id = u.id
            join roles r on r.id = ur.role_id
            where r.code = 'ADMIN' and u.status = 'ACTIVE'
            """, nativeQuery = true)
    long countActiveAdmins();
}

interface RoleRepository extends JpaRepository<RoleEntity, UUID> {
    Optional<RoleEntity> findByCode(String code);
    List<RoleEntity> findAllByOrderByCodeAsc();
}

interface PermissionRepository extends JpaRepository<PermissionEntity, UUID> {
    List<PermissionEntity> findAllByOrderByCodeAsc();

    @Query(value = """
            select p.code from permissions p
            join role_permissions rp on rp.permission_id = p.id
            join user_roles ur on ur.role_id = rp.role_id
            where ur.user_id = :userId
            """, nativeQuery = true)
    List<String> codesForUser(UUID userId);
}

interface UserRoleRepository extends JpaRepository<UserRole, UserRole.Key> {
    @Query(value = "select r.code from roles r join user_roles ur on ur.role_id = r.id where ur.user_id = :userId", nativeQuery = true)
    List<String> codesForUser(UUID userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "delete from user_roles where user_id = :userId", nativeQuery = true)
    void deleteForUser(UUID userId);

    @Modifying
    @Query(value = "insert into user_roles (user_id, role_id) values (:userId, :roleId)", nativeQuery = true)
    void grant(@Param("userId") UUID userId, @Param("roleId") UUID roleId);
}

interface RefreshSessionRepository extends JpaRepository<RefreshSession, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from RefreshSession s where s.tokenHash = :hash")
    Optional<RefreshSession> lockByHash(String hash);

    @Modifying
    @Query("update RefreshSession s set s.revokedAt = :now where s.familyId = :familyId and s.revokedAt is null")
    int revokeFamily(UUID familyId, java.time.Instant now);

    @Modifying
    @Query("update RefreshSession s set s.revokedAt = :now where s.userId = :userId and s.revokedAt is null")
    int revokeUser(UUID userId, java.time.Instant now);
}

interface AccountTokenRepository extends JpaRepository<AccountToken, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from AccountToken t where t.tokenHash = :hash")
    Optional<AccountToken> lockByHash(String hash);

    @Modifying
    @Query("""
            update AccountToken t set t.usedAt = :now
            where t.userId = :userId and t.purpose = :purpose and t.usedAt is null
            """)
    int invalidateUnused(UUID userId, String purpose, java.time.Instant now);
}
