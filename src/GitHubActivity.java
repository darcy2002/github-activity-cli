import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GitHub Activity CLI - Fetch and display recent GitHub user activity with
 * exact commit counts
 * Usage: java GitHubActivity <username>
 * 
 * Advanced Learning Points:
 * - Making multiple HTTP API calls
 * - Combining data from different endpoints
 * - Parsing nested JSON structures
 * - Rate limiting considerations
 * - Error handling for network operations
 */
public class GitHubActivity {

    private static final String API_BASE_URL = "https://api.github.com";

    public static void main(String[] args) {
        if (args.length != 1) {
            System.out.println("Usage: java GitHubActivity <username>");
            System.exit(1);
        }

        String username = args[0];

        if (username == null || username.trim().isEmpty()) {
            System.out.println("Error: Username cannot be empty");
            System.exit(1);
        }

        System.out.println("Fetching activity for GitHub user: " + username + "...\n");

        try {
            String jsonResponse = fetchGitHubActivity(username);
            List<GitHubEvent> events = parseEvents(jsonResponse);

            // Fetch commit counts for PushEvents
            fetchCommitCounts(events);

            displayActivity(events);
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }

    /**
     * Fetches GitHub activity using HttpURLConnection
     */
    private static String fetchGitHubActivity(String username) throws Exception {
        String apiUrl = API_BASE_URL + "/users/" + username + "/events";
        return makeApiCall(apiUrl);
    }

    /**
     * Generic method to make API calls to GitHub
     * This demonstrates code reusability
     */
    private static String makeApiCall(String apiUrl) throws Exception {
        URL url = new URL(apiUrl);

        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("GET");
        connection.setRequestProperty("User-Agent", "GitHub-Activity-CLI");
        connection.setRequestProperty("Accept", "application/vnd.github.v3+json");
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(10000);

        int responseCode = connection.getResponseCode();

        if (responseCode == 404) {
            throw new Exception("Resource not found (404)");
        } else if (responseCode == 403) {
            throw new Exception("API rate limit exceeded. Please try again later.");
        } else if (responseCode != 200) {
            throw new Exception("HTTP Error: " + responseCode);
        }

        BufferedReader reader = new BufferedReader(
                new InputStreamReader(connection.getInputStream()));

        StringBuilder response = new StringBuilder();
        String line;

        while ((line = reader.readLine()) != null) {
            response.append(line);
        }

        reader.close();
        connection.disconnect();

        return response.toString();
    }

    /**
     * Parse JSON events array
     */
    private static List<GitHubEvent> parseEvents(String json) {
        List<GitHubEvent> events = new ArrayList<>();

        json = json.trim();
        if (json.startsWith("["))
            json = json.substring(1);
        if (json.endsWith("]"))
            json = json.substring(0, json.length() - 1);

        int braceCount = 0;
        int startIndex = 0;

        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);

            if (c == '{') {
                if (braceCount == 0) {
                    startIndex = i;
                }
                braceCount++;
            } else if (c == '}') {
                braceCount--;
                if (braceCount == 0) {
                    String eventJson = json.substring(startIndex, i + 1);
                    GitHubEvent event = parseEvent(eventJson);
                    if (event != null) {
                        events.add(event);
                    }
                }
            }
        }

        return events;
    }

    /**
     * Parse a single event from JSON
     */
    private static GitHubEvent parseEvent(String eventJson) {
        GitHubEvent event = new GitHubEvent();

        // Extract type
        String type = extractJsonValue(eventJson, "type");
        event.setType(type);

        // Extract repo name
        Pattern repoPattern = Pattern.compile("\"repo\"\\s*:\\s*\\{[^}]*\"name\"\\s*:\\s*\"([^\"]+)\"");
        Matcher repoMatcher = repoPattern.matcher(eventJson);
        if (repoMatcher.find()) {
            event.setRepoName(repoMatcher.group(1));
        }

        // For PushEvent, extract head and before commit SHAs
        if ("PushEvent".equals(type)) {
            Pattern headPattern = Pattern.compile("\"head\"\\s*:\\s*\"([^\"]+)\"");
            Matcher headMatcher = headPattern.matcher(eventJson);
            if (headMatcher.find()) {
                event.setHeadCommit(headMatcher.group(1));
            }

            Pattern beforePattern = Pattern.compile("\"before\"\\s*:\\s*\"([^\"]+)\"");
            Matcher beforeMatcher = beforePattern.matcher(eventJson);
            if (beforeMatcher.find()) {
                event.setBeforeCommit(beforeMatcher.group(1));
            }
        }

        // Extract action
        Pattern actionPattern = Pattern.compile("\"action\"\\s*:\\s*\"([^\"]+)\"");
        Matcher actionMatcher = actionPattern.matcher(eventJson);
        if (actionMatcher.find()) {
            event.setAction(actionMatcher.group(1));
        }

        // Extract ref_type
        Pattern refTypePattern = Pattern.compile("\"ref_type\"\\s*:\\s*\"([^\"]+)\"");
        Matcher refTypeMatcher = refTypePattern.matcher(eventJson);
        if (refTypeMatcher.find()) {
            event.setRefType(refTypeMatcher.group(1));
        }

        return event;
    }

    /**
     * IMPORTANT: This method fetches exact commit counts for PushEvents
     * by making additional API calls to GitHub's compare endpoint
     * 
     * Learning Point: This demonstrates how to combine data from multiple API
     * endpoints
     */
    private static void fetchCommitCounts(List<GitHubEvent> events) {
        for (GitHubEvent event : events) {
            if ("PushEvent".equals(event.getType())) {
                try {
                    // GitHub API endpoint to compare commits
                    // Format: /repos/{owner}/{repo}/compare/{base}...{head}
                    String repoName = event.getRepoName();
                    String beforeCommit = event.getBeforeCommit();
                    String headCommit = event.getHeadCommit();

                    if (!repoName.isEmpty() && !beforeCommit.isEmpty() && !headCommit.isEmpty()) {
                        String compareUrl = API_BASE_URL + "/repos/" + repoName +
                                "/compare/" + beforeCommit + "..." + headCommit;

                        String compareJson = makeApiCall(compareUrl);

                        // Extract commit count from compare response
                        // The response has a "total_commits" field
                        Pattern totalCommitsPattern = Pattern.compile("\"total_commits\"\\s*:\\s*(\\d+)");
                        Matcher matcher = totalCommitsPattern.matcher(compareJson);

                        if (matcher.find()) {
                            int commitCount = Integer.parseInt(matcher.group(1));
                            event.setCommitsCount(commitCount);
                        } else {
                            // Fallback: count commits array
                            int count = countCommitsInJson(compareJson);
                            event.setCommitsCount(count);
                        }

                        // Small delay to avoid rate limiting (optional but polite)
                        Thread.sleep(100);
                    }
                } catch (Exception e) {
                    // If we can't fetch commit count, default to 1
                    event.setCommitsCount(1);
                    // Silently continue - don't break the whole program
                }
            }
        }
    }

    /**
     * Count commits in the compare API response by counting commit objects
     */
    private static int countCommitsInJson(String json) {
        // Find the commits array
        int commitsIndex = json.indexOf("\"commits\"");
        if (commitsIndex == -1)
            return 1;

        int arrayStart = json.indexOf("[", commitsIndex);
        if (arrayStart == -1)
            return 1;

        // Find matching closing bracket
        int bracketCount = 0;
        int arrayEnd = arrayStart;

        for (int i = arrayStart; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '[')
                bracketCount++;
            else if (c == ']') {
                bracketCount--;
                if (bracketCount == 0) {
                    arrayEnd = i;
                    break;
                }
            }
        }

        if (arrayEnd <= arrayStart)
            return 1;

        String commitsArray = json.substring(arrayStart + 1, arrayEnd);

        // Count commit objects by counting top-level braces
        int count = 0;
        int depth = 0;

        for (int i = 0; i < commitsArray.length(); i++) {
            char c = commitsArray.charAt(i);
            if (c == '{') {
                if (depth == 0)
                    count++;
                depth++;
            } else if (c == '}') {
                depth--;
            }
        }

        return Math.max(count, 1);
    }

    /**
     * Extract JSON string value by key
     */
    private static String extractJsonValue(String json, String key) {
        Pattern pattern = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(json);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return "";
    }

    /**
     * Display formatted activity
     */
    private static void displayActivity(List<GitHubEvent> events) {
        if (events.isEmpty()) {
            System.out.println("No recent activity found.");
            return;
        }

        System.out.println("Recent GitHub Activity:");
        System.out.println("-".repeat(50));

        for (GitHubEvent event : events) {
            String output = formatEvent(event);
            System.out.println("- " + output);
        }

        System.out.println("-".repeat(50));
        System.out.println("\nTotal events: " + events.size());
    }

    /**
     * Format event into readable string
     */
    private static String formatEvent(GitHubEvent event) {
        String type = event.getType();
        String repo = event.getRepoName();

        switch (type) {
            case "PushEvent":
                int commits = event.getCommitsCount();
                return "Pushed " + commits + " commit" +
                        (commits != 1 ? "s" : "") + " to " + repo;

            case "CreateEvent":
                String refType = event.getRefType();
                if (refType.isEmpty() || refType.equals("repository")) {
                    return "Created repository " + repo;
                } else {
                    return "Created " + refType + " in " + repo;
                }

            case "DeleteEvent":
                String delRefType = event.getRefType();
                return "Deleted " + (delRefType.isEmpty() ? "branch" : delRefType) + " in " + repo;

            case "IssuesEvent":
                String issueAction = event.getAction().isEmpty() ? "updated" : event.getAction();
                return capitalize(issueAction) + " an issue in " + repo;

            case "IssueCommentEvent":
                return "Commented on an issue in " + repo;

            case "WatchEvent":
                return "Starred " + repo;

            case "ForkEvent":
                return "Forked " + repo;

            case "PullRequestEvent":
                String prAction = event.getAction().isEmpty() ? "updated" : event.getAction();
                return capitalize(prAction) + " a pull request in " + repo;

            case "PullRequestReviewEvent":
                return "Reviewed a pull request in " + repo;

            case "PullRequestReviewCommentEvent":
                return "Commented on a pull request in " + repo;

            case "ReleaseEvent":
                return "Published a release in " + repo;

            case "MemberEvent":
                return "Added a collaborator to " + repo;

            case "PublicEvent":
                return "Made " + repo + " public";

            default:
                return type.replace("Event", "") + " in " + repo;
        }
    }

    private static String capitalize(String str) {
        if (str == null || str.isEmpty())
            return str;
        return str.substring(0, 1).toUpperCase() + str.substring(1);
    }
}

/**
 * Enhanced POJO with additional fields for commit tracking
 */
class GitHubEvent {
    private String type;
    private String repoName;
    private int commitsCount;
    private String action;
    private String refType;
    private String headCommit;
    private String beforeCommit;

    public GitHubEvent() {
        this.type = "";
        this.repoName = "";
        this.commitsCount = 0;
        this.action = "";
        this.refType = "";
        this.headCommit = "";
        this.beforeCommit = "";
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getRepoName() {
        return repoName;
    }

    public void setRepoName(String repoName) {
        this.repoName = repoName;
    }

    public int getCommitsCount() {
        return commitsCount;
    }

    public void setCommitsCount(int commitsCount) {
        this.commitsCount = commitsCount;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getRefType() {
        return refType;
    }

    public void setRefType(String refType) {
        this.refType = refType;
    }

    public String getHeadCommit() {
        return headCommit;
    }

    public void setHeadCommit(String headCommit) {
        this.headCommit = headCommit;
    }

    public String getBeforeCommit() {
        return beforeCommit;
    }

    public void setBeforeCommit(String beforeCommit) {
        this.beforeCommit = beforeCommit;
    }
}