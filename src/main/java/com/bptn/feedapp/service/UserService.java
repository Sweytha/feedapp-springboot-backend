package com.bptn.feedapp.service;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.bptn.feedapp.exception.domain.EmailExistException;
import com.bptn.feedapp.exception.domain.EmailNotVerifiedException;
import com.bptn.feedapp.exception.domain.UserNotFoundException;
import com.bptn.feedapp.exception.domain.UsernameExistException;
import com.bptn.feedapp.jpa.Profile;
import com.bptn.feedapp.jpa.User;
import com.bptn.feedapp.provider.ResourceProvider;
import com.bptn.feedapp.repository.UserRepository;
import com.bptn.feedapp.security.JwtService;

//Business logic layer
@Service
public class UserService {

	final Logger logger = LoggerFactory.getLogger(this.getClass());

	@Autowired
	UserRepository userRepository;

	@Autowired
	EmailService emailService;

	@Autowired
	PasswordEncoder passwordEncoder;

	@Autowired
	AuthenticationManager authenticationManager;

	@Autowired
	JwtService jwtService;

	@Autowired
	ResourceProvider provider;

	// call the listUsers() method from UserRepository
	public List<User> listUsers() {

		// findAll() -> SELECT * from "User"
		return this.userRepository.findAll();

	}

	// call the findByUsername(String username) method from UserRepository
	public Optional<User> findByUsername(String username) {

		return this.userRepository.findByUsername(username);
	}

	public void createUser(User user) {

		// INSERT INTO public."User"("firstName", "lastName", username, phone,
		// "emailId", password, "emailVerified", "createdOn")
		// VALUES (?, ?, ?, ?, ?, ?, ?, ?);
		this.userRepository.save(user);

	}

	private void validateUsernameAndEmail(String username, String emailId) {

		this.userRepository.findByUsername(username).ifPresent(u -> {
			throw new UsernameExistException(String.format("Username already exists, %s", u.getUsername()));
		});

		this.userRepository.findByEmailId(emailId).ifPresent(u -> {
			throw new EmailExistException(String.format("Email already exists, %s", u.getEmailId()));
		});

	}

	public User signup(User user) {

		// convert the username and password to all lowercase
		user.setUsername(user.getUsername().toLowerCase());
		user.setEmailId(user.getEmailId().toLowerCase());

		// validate and check if username or emailId exists
		// if it exists handle it with exceptions
		// ExceptionHandling class -> global exception handler handles this exception
		// with appropriate response codes
		this.validateUsernameAndEmail(user.getUsername(), user.getEmailId());

		user.setEmailVerified(false);
		user.setPassword(this.passwordEncoder.encode(user.getPassword())); // we are encoding the password here

		user.setCreatedOn(Timestamp.from(Instant.now()));

		// INSERT INTO public."User"("firstName", "lastName", username, phone,
		// "emailId", password, "emailVerified", "createdOn")
		// VALUES (?, ?, ?, ?, ?, ?, ?, ?);
		this.userRepository.save(user);

		this.emailService.sendVerificationEmail(user); // sends verification email

		return user;

	}

	public void verifyEmail() {

		String username = SecurityContextHolder.getContext().getAuthentication().getName();

		User user = this.userRepository.findByUsername(username)
				.orElseThrow(() -> new UserNotFoundException(String.format("Username doesn't exist, %s", username)));

		user.setEmailVerified(true);

		this.userRepository.save(user); // UPDATE into "User" SET "emailVerified"=true where "username"=?;
	}

	// helper method
	private static User isEmailVerified(User user) {

		if (user.getEmailVerified().equals(false)) {
			throw new EmailNotVerifiedException(String.format("Email requires verification, %s", user.getEmailId()));
		}

		return user;
	}

	// helper method
	private Authentication authenticate(String username, String password) {
		return this.authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(username, password));
	}

	public User authenticate(User user) {

		/* Spring Security Authentication. */
		this.authenticate(user.getUsername(), user.getPassword());

		/* Get User from the DB. */
		return this.userRepository.findByUsername(user.getUsername()).map(UserService::isEmailVerified).get();
	}

	// once the user logs in successfully, the JWT token is generated using
	// JwtService class and ResourceProvider class
	// then JWT token is added to header of the response
	// under Authorization as the key and the value is the JWT
	public HttpHeaders generateJwtHeader(String username) {
		HttpHeaders headers = new HttpHeaders();
		headers.add(AUTHORIZATION, this.jwtService.generateJwtToken(username, this.provider.getJwtExpiration()));

		return headers;
	}

	public void sendResetPasswordEmail(String emailId) {

		// Query the User table to check if the user exists with that respective emailId
		// if the user with that emailId exists, we will get the Optional<User> object
		Optional<User> opt = this.userRepository.findByEmailId(emailId);

		if (opt.isPresent()) {
			this.emailService.sendResetPasswordEmail(opt.get()); // sends password email to the user
		} else {
			logger.debug("Email doesn't exist, {}", emailId);
		}
	}

	// We first get the username from Spring security context holder
	// we check if the user exists-> if yes, allow the user to reset the password
	// successfully
	// if the user does not exist we handle it with UserNotFoundException
	public void resetPassword(String password) {

		String username = SecurityContextHolder.getContext().getAuthentication().getName();

		User user = this.userRepository.findByUsername(username)
				.orElseThrow(() -> new UserNotFoundException(String.format("Username doesn't exist, %s", username)));

		user.setPassword(this.passwordEncoder.encode(password));

		this.userRepository.save(user); // UPDATE into "User" SET "password"='new_password' where "username"=?;
	}

	// we pass the token we get after logging in, to JWTAuthorization filter
	// if the token is valid, JwtService helps to getSubject() from the token ->
	// which is the username
	// the username is stored to Spring security context holder
	// we check if the username is still present in the DB using
	// userRepository.findByUsername(username) method
	// if the user don't exist handle it with UserNotFoundException
	// if it exists, return the User Object
	public User getUser() {

		String username = SecurityContextHolder.getContext().getAuthentication().getName();

		/* Get User from the DB. */
		return this.userRepository.findByUsername(username)
				.orElseThrow(() -> new UserNotFoundException(String.format("Username doesn't exist, %s", username)));
	}

	private void updateValue(Supplier<String> getter, Consumer<String> setter) {

		Optional.ofNullable(getter.get())
				// .filter(StringUtils::hasText)
				.map(String::trim).ifPresent(setter);
	}

	private void updatePassword(Supplier<String> getter, Consumer<String> setter) {

		Optional.ofNullable(getter.get()).filter(StringUtils::hasText).map(this.passwordEncoder::encode)
				.ifPresent(setter);
	}

	private User updateUser(User user, User currentUser) {

		this.updateValue(user::getFirstName, currentUser::setFirstName);
		this.updateValue(user::getLastName, currentUser::setLastName);
		this.updateValue(user::getPhone, currentUser::setPhone);
		this.updateValue(user::getEmailId, currentUser::setEmailId);
		this.updatePassword(user::getPassword, currentUser::setPassword);

		return this.userRepository.save(currentUser);
	}

	public User updateUser(User user) {

		String username = SecurityContextHolder.getContext().getAuthentication().getName();

		/* Validates the new email if provided */
		this.userRepository.findByEmailId(user.getEmailId()).filter(u -> !u.getUsername().equals(username))
				.ifPresent(u -> {
					throw new EmailExistException(String.format("Email already exists, %s", u.getEmailId()));
				});

		/* Get and Update User */
		return this.userRepository.findByUsername(username).map(currentUser -> this.updateUser(user, currentUser))
				.orElseThrow(() -> new UserNotFoundException(String.format("Username doesn't exist, %s", username)));
	}

	private User updateUserProfile(Profile profile, User user) {

		Profile currentProfile = user.getProfile();

		if (Optional.ofNullable(currentProfile).isPresent()) {

			this.updateValue(profile::getHeadline, currentProfile::setHeadline);
			this.updateValue(profile::getBio, currentProfile::setBio);
			this.updateValue(profile::getCity, currentProfile::setCity);
			this.updateValue(profile::getCountry, currentProfile::setCountry);
			this.updateValue(profile::getPicture, currentProfile::setPicture);
		} else {
			user.setProfile(profile);
			profile.setUser(user);
		}

		return this.userRepository.save(user);
	}

	public User updateUserProfile(Profile profile) {

		String username = SecurityContextHolder.getContext().getAuthentication().getName();

		/* Get and Update User */
		return this.userRepository.findByUsername(username).map(user -> this.updateUserProfile(profile, user))
				.orElseThrow(() -> new UserNotFoundException(String.format("Username doesn't exist, %s", username)));
	}

}

//https://docs.spring.io/spring-data/commons/docs/current/api/org/springframework/data/repository/CrudRepository.html
//UserRepository extends JpaRepository which has CrudRepository as a super interface
//it can inherit methods from JpaRepository and its super interface CrudRepository
//findAll() method is inherited from CrudRepository
//findByUsername(String username) is method from UserRepository
//save method is inherited from CrudRepository

//authenticate(User user)
//<U> Optional<U>	map(Function<? super T,? extends U> mapper) is present in Optional class
//Function is functional interface -> SAM ->R apply(T t)
//R apply(T t) is implemented using static method reference ClassName::staticMethodName