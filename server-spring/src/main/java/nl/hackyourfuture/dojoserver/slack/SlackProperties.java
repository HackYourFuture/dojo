package nl.hackyourfuture.dojoserver.slack;

import jakarta.validation.constraints.NotEmpty;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.Set;

/** Everything under `dojo.slack`. The token and channel are optional — unset means notifications are off. */
@Validated
@ConfigurationProperties(prefix = "dojo.slack")
public record SlackProperties(
        String botToken,
        String notificationChannelId,

        @NotEmpty
        Set<String> sensitiveFields
) {
    boolean isConfigured() {
        return hasText(botToken) && hasText(notificationChannelId);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    @Override
    public @NonNull String toString() {
        return String.format("botToken = *****, notificationChannelId = %s", notificationChannelId);
    }
}
