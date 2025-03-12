package com.bptn.feedapp.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bptn.feedapp.domain.PageResponse;
import com.bptn.feedapp.jpa.Feed;
import com.bptn.feedapp.jpa.FeedMetaData;
import com.bptn.feedapp.service.FeedService;

@CrossOrigin
@RestController
@RequestMapping("/feeds")
public class FeedController {

	final Logger logger = LoggerFactory.getLogger(this.getClass());

	@Autowired
	FeedService feedService;

	@PostMapping
	public Feed createFeed(@RequestBody Feed feed) {

		logger.debug("Creating Feed");

		return this.feedService.createFeed(feed);
	}

	@GetMapping("/{feedId}")
	public Feed getFeed(@PathVariable int feedId) {

		logger.debug("Getting Feed, feedId: {}", feedId);

		return this.feedService.getFeedById(feedId);
	}

	@GetMapping("/user/{pageNum}/{pageSize}")
	public PageResponse<Feed> getUserFeeds(@PathVariable int pageNum, @PathVariable int pageSize) {

		logger.debug("Getting User Feeds List, pageNum: {}, pageSize: {}", pageNum, pageSize);

		return this.feedService.getUserFeeds(pageNum, pageSize);
	}

	@GetMapping("/other/{pageNum}/{pageSize}")
	public PageResponse<Feed> getOtherUsersFeeds(@PathVariable int pageNum, @PathVariable int pageSize) {

		logger.debug("Getting Other Users Feeds List, pageNum: {}, pageSize: {}", pageNum, pageSize);

		return this.feedService.getOtherUsersFeeds(pageNum, pageSize);
	}
	
	@PostMapping("/meta/{feedId}")
	public FeedMetaData createFeedMetaData(@PathVariable int feedId, @RequestBody FeedMetaData meta) {
	        
	    logger.debug("Creating FeedMetaData, feedId: {}", feedId);
	        
	    return this.feedService.createFeedMetaData(feedId, meta);
	}
	
	@DeleteMapping("/{feedId}")
	public void deleteFeed(@PathVariable int feedId) {
	        
	    logger.debug("Deleting Feed, feedId: {}", feedId);
	        
	    this.feedService.deleteFeed(feedId);    
	}

}
//Protected endpoints
//POST REQUEST -> http://localhost:8080/feeds -> Request body and JWT in header
//GET request --> http://localhost:8080/feeds/{feedId} -> feedId is path variable and JWT in header
//GET request --> http://localhost:8080/feeds/user/{pageNum}/{pageSize}--> pageNum and pageSize is path variable and JWT is header
//GET request --> http://localhost:8080/feeds/other/{pageNum}/{pageSize}--> pageNum and pageSize is path variable and JWT is header
//POST request --> http://localhost:8080/feeds/meta/{feedId} -> feedId is a path variable, FeedMetaData is request body and
//JWT is the header

//DELETE request --> http://localhost:8080/feeds/{feedId} --> feedId is path variable and JWT is header