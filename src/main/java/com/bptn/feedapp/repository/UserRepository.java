package com.bptn.feedapp.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bptn.feedapp.jpa.User;

public interface UserRepository extends JpaRepository<User, Integer> {

	
    Optional<User> findByUsername(String username); //select * from "User" where "username"=?
    Optional<User> findByEmailId(String email);     // select * from "User" where "emailId" =?
}


