package com.bptn.feedapp.service;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.bptn.feedapp.domain.PageResponse;
import com.bptn.feedapp.exception.domain.FeedNotFoundException;
import com.bptn.feedapp.exception.domain.FeedNotUserException;
import com.bptn.feedapp.exception.domain.LikeExistException;
import com.bptn.feedapp.exception.domain.UserNotFoundException;
import com.bptn.feedapp.jpa.Feed;
import com.bptn.feedapp.jpa.FeedMetaData;
import com.bptn.feedapp.jpa.User;
import com.bptn.feedapp.repository.FeedMetaDataRepository;
import com.bptn.feedapp.repository.FeedRepository;
import com.bptn.feedapp.repository.UserRepository;

@Service
public class FeedService {

	final Logger logger = LoggerFactory.getLogger(this.getClass());

	@Autowired
	UserRepository userRepository;

	@Autowired
	FeedRepository feedRepository;

	@Autowired
	FeedMetaDataRepository feedMetaDataRepository;

	public Feed createFeed(Feed feed) {

		String username = SecurityContextHolder.getContext().getAuthentication().getName();

		User user = this.userRepository.findByUsername(username)
				.orElseThrow(() -> new UserNotFoundException(String.format("Username doesn't exist, %s", username)));

		feed.setUser(user);
		feed.setCreatedOn(Timestamp.from(Instant.now()));

		return this.feedRepository.save(feed);
	}

	public Feed getFeedById(int feedId) {

		// select * from "Feed" where "feedId"=? --> findById(feedId) method is
		// inherited from CrudRepository
		// which is a parent interface of JpaRepository
		return this.feedRepository.findById(feedId)
				.orElseThrow(() -> new FeedNotFoundException(String.format("Feed doesn't exist, %d", feedId)));
	}

	// to retrieve the feeds associated with the user who is currently on the
	// session
	public PageResponse<Feed> getUserFeeds(int pageNum, int pageSize) {

		// retrieve the username from the Spring security context holder
		String username = SecurityContextHolder.getContext().getAuthentication().getName();

		// check if the user exists , if not handle that with an exception
		User user = this.userRepository.findByUsername(username)
				.orElseThrow(() -> new UserNotFoundException(String.format("Username doesn't exist, %s", username)));

		// call Page<Feed> findByUser(User user, Pageable pageable); from FeedRepository
		// Pageable is an interface and we will use PageRequest as the implementation
		// class
		// We call the static PageRequest of(int pageNumber, int pageSize, Sort sort)
		// we will sort to have latest feeds on the top
		Page<Feed> paged = this.feedRepository.findByUser(user,
				PageRequest.of(pageNum, pageSize, Sort.by("feedId").descending()));

		return new PageResponse<Feed>(paged);
	}

	// to retrieve feeds associated with all other users other than the user who is
	// currently on the session
	// to return the response as PageResponse<Feed>
	public PageResponse<Feed> getOtherUsersFeeds(int pageNum, int pageSize) {

		// retrieve the username from the Spring security context holder
		String username = SecurityContextHolder.getContext().getAuthentication().getName();

		// check if the user exists , if not handle that with an exception
		User user = this.userRepository.findByUsername(username)
				.orElseThrow(() -> new UserNotFoundException(String.format("Username doesn't exist, %s", username)));

		// call Page<Feed> findByUserNot(User user, Pageable pageable); from
		// FeedRepository
		// Pageable is an interface and we will use PageRequest as the implementation
		// class
		// We call the static PageRequest of(int pageNumber, int pageSize, Sort sort)
		// we will sort to have latest feeds on the top
		Page<Feed> paged = this.feedRepository.findByUserNot(user,
				PageRequest.of(pageNum, pageSize, Sort.by("feedId").descending()));

		return new PageResponse<Feed>(paged);
	}

	public FeedMetaData createFeedMetaData(int feedId, FeedMetaData meta) {

		// retrieve the username from the Spring security context holder
		String username = SecurityContextHolder.getContext().getAuthentication().getName();

		// check if the username exists by using Optional<User> findByUsername(String
		// username); method
		// if the user don't exist we handle it UserNotFoundException
		User user = this.userRepository.findByUsername(username)
				.orElseThrow(() -> new UserNotFoundException(String.format("Username doesn't exist, %s", username)));

		// checks if the Feed exists for the feedId, if the feed don't exist handle it
		// with FeedNotFoundException
		// we use findById method inherited from CrudRepository
		Feed feed = this.feedRepository.findById(feedId)
				.orElseThrow(() -> new FeedNotFoundException(String.format("Feed doesn't exist, %d", feedId)));

		FeedMetaData newMeta = new FeedMetaData();

		// initialize isLike to false
		newMeta.setIsLike(false);
		// associate the newMeta user attribute to the User object we retrieved in the
		// previous step
		newMeta.setUser(user);
		// associate the newMeta feed attribute to the Feed object we retrieved in the
		// previous step
		newMeta.setFeed(feed);
		// set the setCreatedOn to current time
		newMeta.setCreatedOn(Timestamp.from(Instant.now()));

		// Check the isLike attribute of the meta object is present and not null
		if (Optional.ofNullable(meta.getIsLike()).isPresent()) {

			// set the isLike attribute of the newMeta object to the isLike attribute from
			// meta
			newMeta.setIsLike(meta.getIsLike());

			// if the isLike attribute of the meta object is true
			if (meta.getIsLike()) {

				// check if the user who is on the session has already liked the Feed
				// if yes, handle it with LikeExistException
				feed.getFeedMetaData().stream().filter(m -> m.getUser().getUsername().equals(username))
						.filter(m -> m.getIsLike().equals(true)).findAny().ifPresent(m -> {
							throw new LikeExistException(
									String.format("Feed already liked, feedId: %d, username: %s", feedId, username));
						});

				newMeta.setComment("");
			}
		}

		// if the user comments and do not like the post
		// then newMeta object's comment attribute will be meta object's comment
		// attribute
		if (!newMeta.getIsLike()) {
			newMeta.setComment(meta.getComment());
		}

		// insert the newMeta object into the FeedMetaData table using
		// FeedMetaDataRepository
		return this.feedMetaDataRepository.save(newMeta);
	}

	public void deleteFeed(int feedId) {

		String username = SecurityContextHolder.getContext().getAuthentication().getName();

		//check if the feed exists in the database by using findById method
		//if the feed don't exist handle it with FeedNotFoundException
		Feed feed = this.feedRepository.findById(feedId)
				.orElseThrow(() -> new FeedNotFoundException(String.format("Feed doesn't exist, %d", feedId)));

		//check if the feed belongs the user in the session
		//if the feed does not belong to the user, handle it with FeedNotUserException
		Optional.of(feed).filter(f -> f.getUser().getUsername().equals(username))
				.orElseThrow(() -> new FeedNotUserException(String
						.format("Feed doesn't belong to current User, feedId: %d, username: %s", feedId, username)));

		//delete the record in the Feed table using FeedRepository
		this.feedRepository.delete(feed);
	}

}
