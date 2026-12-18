

What is the flow?

Register flow:

The user sends new username and password to backend
The system receives new username and password
The system hashes password and saves username and hashed password into database



Login flow:

The user sends username and password to the backend
The system checks username and password in database
The system returns a pair of access token and refresh token



Access token creation:


The system gets user id
The system builds the JWT payload with userId, role, iat and exp
The system signs the JWT payload with secret key 
The system returns the JWT payload


Authorization:

The user sends Authorization: Bearer <token>  
The system verifies signature and expiration
The system extracts JWT payload (userId, role, iat, exp)
The system loads user & checks enabled/roles/permissions.


JwtService
generateAccessToken
  stores userId into subject
  issuedAt
  expiration
  signs key
  returns the token

why do we need to store userId to a subject?
Because Jwt works in stateless, all the requests will need to send a Bearer: <Token> ; Spring Boot provides a standard way for you to put your userId into a Token



extractUserId
  enables JwtParserBuilder (a checklist)
  writes a key onto the checklist
  builds a checklist with the key, so multiple threads can read the checklist at the same time (read-only)
  validates token -> checks expiration -> returns a Claim
  gets the payload from decrypted claim -> get Subject(userId)


CustomeUserDetails
Why do we need it?
We don't need to create a constructor for User in every Authentication files
Allows access to userId, userName, hashedPassword, account states and account roles

implements UserDetails
Override methods:
getAuthorites()
getUsername()

Non Override methods:
getRole()
getStatus()



CustomeUserDetailsService
Because CustomUserDetails only gives userName, password it doesn't tell that if the user exists or not
loadUserByUsername()
loadUserById()


SecurityConfig
Why do we need SecurityConfig?
Sets global securiy rules, URL permissions, session policy and register core beans -> configures securiy policy && firewall
What do we need it? why don't we merge it in CustomeUserDetailsService or CustomUserDetails. 
CustomUserDetails works as an adapter, so Spring Boot knows how to read an user's username, hashedPassword, roles. 
CustomeUserDetailsService checks if the user exists or not, SecurityConfig configures how jwt works


Three cores Beans:

passwordEncoder()
returns ByCryptPasswordEncoder() -> make it harder to decrypt password (nearly impossible), you also need it in UserService to create new hashed password and store it in the database

Refinement: BCrypt performs one-way hashing, not encryption. A hashed password is never decrypted back into plain text—not even by your own backend. When a user logs in, BCrypt hashes the incoming password and checks if the new hash mathematically matches the stored hash.

authenticationManager()
An built-in method to handle incoming requests

Calls your CustomeUserDetailsService to load user from the database
Uses your passwordEncoder to checks if the password matches the stored hash
returns an authenticated user or BadCredentialsException

Refinement: AuthenticationManager is a Spring bean (object) dedicated specifically to verifying login credentials (username + password) when you call .authenticate(...) in your login logic. It is SecurityFilterChain—not AuthenticationManager—that intercepts every incoming HTTP request.

securityFilterChain()
Acts as a filter and configures the global HTTP configs

turns of the csrf because you don't need session authentication
creates a new session policy: stateless as jwt operates under stateless conditions where the backend doesn't save the session, but each incoming requests contain a Bearer: <Token> itself
authories the incoming requests:
  Public: every request going through /api/auth/login are always be allowed without a token
  Private: every request going through different endpoint requires a token to access
builds the secruityFilterChain as a checklist, so multiple threads can read and handle the requests at the same time with the same rules

Refinement: Your explanation of CSRF, STATELESS sessions, /api/auth/** (permitAll), and thread-safe .build() is right on the money. Just remember one catch: .anyRequest().authenticated() only checks whether Spring's SecurityContext has an authenticated user. To actually extract and verify the Bearer <Token> header on incoming requests, you still need to add a custom JwtAuthenticationFilter into this chain.




JwtAuthenticationFilter
Because my app is stateless so it doesn't remember if the user is authenticated or not, so each incoming request must contain a token itself, this file also helps authorization become more easier later:

Check Authorization: <Bearer>
verify the token with JwtService and extracs userId
Load users from CustomeUserDetailsService
save the authenticated user into SecurityContextHolder


OncePerRequestFilter()

When a user sends a HTTP request, my server may send the request multiple time under the hood, like sending a failed request to render a error page.
This Filter ensures that the JWT filter of this request runs only one time instead of two or three times. Note that HTTP request is just something containing data, the things that actually handle the request and process are the filter or controller
HttpServlet is the underlying Java web standard representing incoming HTTP traffic and outgoing replies 
FilterChain is used to forward the request to the next step
  - without it: The response will send back 200 OK but nothing is run, let alone the controller
  - The flow:
  JwtAuthenticationFilter starts and checks the token
  It calls filterChain.doFilter(request, response) which calls the next securiy filter
  The filter calls filterChain.doFilter() which finally calls controller
  Your controller writes the JSON response into HttpServletResponse and finishes
  The controller calls the filter to send the Response back


Get the Authorization Header
Check if it the header is null or different from "Bearer "
  filterChain.doFilter -> next step
Substring the first 7 characters of the original token
Extracts user id
Check if the user id != null and SecurityContextHolder.getContext().getAuthenticated() == null -> the user haven't been authenticated yet
  Gets the UserDetails based on user id
  Checks if the user token, id are valid, and the user is enabled
  Sets authenticates information
  Saves the user's IP address (My app works absolutely fine without it)
  Saves the authenticates information


SecurityContextHolder: it stores the current user' SecurityContext (who the user is and their authorities/roles)
Spring Boot's securiy filters later (like .anyRequest().authenticated() or @PreAuthorize("hasRole('ADMIN')")) look inside SecurityContext to decide a request should be allowed for forbidden (401 or 403) -> Moreover, it allows controllers and services to know that who the user is for fetching their data

userDetails.isEnabled()
  Checks whether the account is active
  -> it is need to be @Override, if not it will return true for every request

UsernamePasswordAuthenticationToken
  Despite the name, it is a Spring Boot's standard authentication object that says "This request is authenticated, here is the user and their roles"
  In JWT filter, we use the 3-argument constructor
      • userDetails → who the user is (principal)
      • null → password/credentials (not needed, because we already verified the JWT)
      • userDetails.getAuthorities() → their roles (ROLE_STUDENT, ROLE_ADMIN, etc.)
  • Passing the authorities in this 3-arg constructor automatically marks the user as authenticated.
  auth.setDetails(...) (and why it's there)
    • new WebAuthenticationDetailsSource().buildDetails(request) attaches extra HTTP request info—specifically the client's IP address (and session ID, if any)—to the Authentication object.
    • Is it required? Technically no—your JWT login and role checks work fine without it. It's just standard Spring Security boilerplate in case you ever need the user's IP address for logging/auditing later.




AuthController.java
AuthenticationManager: it calls CustomeUserDetailsService, PasswordEncoder and checks whether the account .isEnabled(), isAccountNotLocked()
JwtService: to sends back accessToken



