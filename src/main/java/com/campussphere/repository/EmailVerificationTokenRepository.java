package com.campussphere.repository;

import com.campussphere.entity.EmailVerificationToken;
import com.campussphere.enums.TokenType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {

    @Query("SELECT t FROM EmailVerificationToken t JOIN FETCH t.user WHERE t.token = :token AND t.tokenType = :tokenType")
    Optional<EmailVerificationToken> findByTokenAndTokenType(@Param("token") String token, @Param("tokenType") TokenType tokenType);

    @Query("SELECT t FROM EmailVerificationToken t JOIN FETCH t.user WHERE t.token = :token")
    Optional<EmailVerificationToken> findByToken(@Param("token") String token);

    Optional<EmailVerificationToken> findTopByUserIdAndTokenTypeAndUsedAtIsNullOrderByCreatedAtDesc(Long userId, TokenType tokenType);
}
