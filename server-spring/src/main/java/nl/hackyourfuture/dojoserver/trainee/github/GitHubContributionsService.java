package nl.hackyourfuture.dojoserver.trainee.github;

import lombok.RequiredArgsConstructor;
import nl.hackyourfuture.dojoserver.shared.exception.DojoNotFoundException;
import nl.hackyourfuture.dojoserver.trainee.github.dto.GitHubContributionsResponse;
import nl.hackyourfuture.dojoserver.trainee.profile.Trainee;
import nl.hackyourfuture.dojoserver.trainee.profile.TraineeRepository;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class GitHubContributionsService {
    private static final Duration CACHE_TIME = Duration.ofHours(24);

    private final TraineeRepository traineeRepository;
    private final GitHubClient gitHubClient;

    // By GitHub handle in lower case.
    private final Map<String, CachedContributions> cache = new ConcurrentHashMap<>();

    public GitHubContributionsResponse getContributions(String traineeId) {
        Trainee trainee = traineeRepository.findById(traineeId)
                .orElseThrow(() -> new DojoNotFoundException("Trainee", traineeId));
        String handle = trainee.getGithubHandle();
        if (handle == null || handle.isBlank()) {
            throw new DojoNotFoundException("The trainee has no GitHub handle");
        }

        String key = handle.toLowerCase(Locale.ROOT);
        CachedContributions cached = cache.get(key);
        if (cached != null && !cached.isExpired()) {
            return cached.contributions();
        }

        GitHubContributionsResponse contributions = gitHubClient.getContributions(handle);
        cache.values().removeIf(CachedContributions::isExpired);
        cache.put(key, new CachedContributions(contributions, Instant.now()));
        return contributions;
    }

    private record CachedContributions(GitHubContributionsResponse contributions, Instant fetchedAt) {
        boolean isExpired() {
            return fetchedAt.plus(CACHE_TIME).isBefore(Instant.now());
        }
    }
}
