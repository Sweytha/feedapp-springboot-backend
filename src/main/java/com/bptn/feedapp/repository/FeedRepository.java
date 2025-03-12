package com.bptn.feedapp.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import com.bptn.feedapp.jpa.Feed;
import com.bptn.feedapp.jpa.User;

public interface FeedRepository extends JpaRepository<Feed, Integer>, PagingAndSortingRepository<Feed, Integer> {
	
	
	//retreive all the feeds associated with the user who is currently in the session
	Page<Feed> findByUser(User user, Pageable pageable);
	
	
	//retreive all the feeds associated with all other users other than once currently on the session
	Page<Feed> findByUserNot(User user, Pageable pageable);

}
