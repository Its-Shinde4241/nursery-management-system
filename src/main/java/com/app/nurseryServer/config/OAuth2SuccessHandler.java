package com.app.nurseryServer.config;

import com.app.nurseryServer.Service.AuthCookieService;
import com.app.nurseryServer.Service.JwtService;
import com.app.nurseryServer.Service.UserService;
import com.app.nurseryServer.model.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;

@Component
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {
    private final UserService userService;
    private final JwtService jwtService;
    private final AuthCookieService authCookieService;


    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    public OAuth2SuccessHandler(UserService userService, JwtService jwtService, AuthCookieService authCookieService) {
        this.userService = userService;
        this.jwtService = jwtService;
        this.authCookieService = authCookieService;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException {

        OAuth2AuthenticationToken oauth = (OAuth2AuthenticationToken) authentication;

        OAuth2User oauthUser = oauth.getPrincipal();

        String email = oauthUser.getAttribute("email");
        String name = oauthUser.getAttribute("name");
        String picture = oauthUser.getAttribute("picture");
        String googleId = oauthUser.getAttribute("sub");

        User user = userService.findByEmail(email)
                .orElseGet(() -> {
                    User newUser = new User();
                    newUser.setEmail(email);
                    newUser.setName(name);
                    newUser.setGoogleId(googleId);
                    newUser.setProfileImageUrl(picture);
                    return userService.createOauthUser(newUser);
                });

        String jwt = jwtService.generateToken(user);


        authCookieService.addAccessToken(response,jwt);

        response.sendRedirect(
                "https://your-frontend.com/oauth-callback"
        );

    }
}
