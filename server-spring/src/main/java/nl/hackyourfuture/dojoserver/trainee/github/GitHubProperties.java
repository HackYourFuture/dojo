package nl.hackyourfuture.dojoserver.trainee.github;

import org.jspecify.annotations.NonNull;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Everything under `dojo.github`. The token is optional — unset means the contribution graph is off. */
@ConfigurationProperties(prefix = "dojo.github")
public record GitHubProperties(String token) {
    boolean isConfigured() {
        return token != null && !token.isBlank();
    }

    @Override
    public @NonNull String toString() {
        return "token = *****";
    }
}
