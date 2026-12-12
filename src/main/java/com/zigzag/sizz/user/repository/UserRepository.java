package com.zigzag.sizz.user.repository;

import java.util.Optional;
import java.util.UUID;
import java.util.List;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.zigzag.sizz.user.model.User;

public interface UserRepository extends JpaRepository<User, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from User u where u.id = :id")
	Optional<User> findByIdForUpdate(@Param("id") UUID id);

	@Query("select distinct u from ScholarshipGrant g join g.student u where u.k40UserId is null order by u.lastName, u.firstName")
	List<User> findUsersPendingK40Enrollment();

	Optional<User> findByK40UserId(String k40UserId);

	Optional<User> findByEmail(String email);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from User u where u.email = :email")
	Optional<User> findByEmailForUpdate(@Param("email") String email);

	boolean existsByEmail(String email);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<User> findFirstById(UUID id);

	String lastName(String lastName);
}
