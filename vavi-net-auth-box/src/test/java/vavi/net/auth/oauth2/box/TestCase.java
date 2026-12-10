/*
 * Copyright (c) 2022 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.net.auth.oauth2.box;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import com.box.sdkgen.client.BoxClient;
import vavi.net.auth.Authenticator;
import vavi.net.auth.UserCredential;
import vavi.net.auth.oauth2.OAuth2AppCredential;
import vavi.net.auth.web.box.BoxLocalUserCredential;
import vavi.util.Debug;
import vavi.util.properties.annotation.Property;
import vavi.util.properties.annotation.PropsEntity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import static org.junit.jupiter.api.Assertions.assertThrows;


/**
 * TestCase.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2022-11-14 nsano initial version <br>
 */
@EnabledIf("localPropertiesExists")
@PropsEntity(url = "file:local.properties")
public class TestCase {

    static boolean localPropertiesExists() {
        return Files.exists(Paths.get("local.properties"));
    }

    @Property(name = "box.email")
    private String email;

    @BeforeEach
    void setup() throws Exception {
        if (localPropertiesExists()) {
            PropsEntity.Util.bind(this);
        }
    }

    @Test
    void test1() throws Exception {
        BoxLocalUserCredential userCredential = new BoxLocalUserCredential(email);
        BoxLocalAppCredential appCredential = new BoxLocalAppCredential();

        // if you got an error, remove refresh token at ~/.vavifuse/box/you@box.com
        BoxClient client = new BoxOAuth2(appCredential).authorize(userCredential);
Debug.println(client.getAuthorization().getNetworkSession().getBaseUrls());
    }

    /** marks that the interactive login is started */
    static class LoginStarted extends IOException {
        LoginStarted(String url) { super(url); }
    }

    /** instead of the real login ui */
    public static class DummyAuthenticator implements Authenticator<UserCredential, String> {
        final OAuth2AppCredential appCredential;
        public DummyAuthenticator(OAuth2AppCredential appCredential) { this.appCredential = appCredential; }
        @Override public String authorize(UserCredential credential) throws IOException {
            throw new LoginStarted(appCredential.getOAuthAuthorizationUrl());
        }
    }

    /** simulates "the refresh token is expired" pattern by invalid stored tokens */
    @Test
    void testExpiredRefreshToken() throws Exception {
        String id = "vavi-net-auth-test-expired@example.com";
        BoxLocalAppCredential appCredential = new BoxLocalAppCredential();
        Path file = Paths.get(System.getProperty("user.home"), ".vavifuse", appCredential.getScheme(), id);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "invalidAccessToken\ninvalidRefreshToken\n");
        try {
            BoxOAuth2 oauth2 = new BoxOAuth2(appCredential);
            Field f = BoxOAuth2.class.getDeclaredField("authenticatorClassName");
            f.setAccessible(true);
            f.set(oauth2, DummyAuthenticator.class.getName());

            LoginStarted e = assertThrows(LoginStarted.class, () -> oauth2.authorize(new BoxLocalUserCredential(id)));
Debug.println("login started: " + e.getMessage());
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
