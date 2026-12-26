package lc;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

/** Fetches one public question from LeetCode's (unofficial) GraphQL endpoint. */
final class LeetCode {
    private LeetCode() {}

    private static final String QUERY = "query q($titleSlug: String!) { question(titleSlug: $titleSlug) { "
        + "questionFrontendId title titleSlug difficulty isPaidOnly content exampleTestcaseList "
        + "codeSnippets { langSlug code } } }";

    static Problem fetch(String slug) throws InterruptedException {
        String url = System.getProperty("lc.endpoint", "https://leetcode.com/graphql");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", QUERY);
        body.put("variables", Map.of("titleSlug", slug));
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
            .header("Content-Type", "application/json")
            .header("Referer", "https://leetcode.com/problems/" + slug + "/")
            .header("User-Agent", "leetcode-harness/1.0")
            .POST(HttpRequest.BodyPublishers.ofString(Json.write(body))).build();
        HttpResponse<String> res;
        try {
            res = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
                .send(req, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw paste("Couldn't reach LeetCode (" + e + ").");
        }
        if (res.statusCode() != 200) throw paste("LeetCode answered with HTTP " + res.statusCode() + ".");
        return parse(res.body(), slug);
    }

    static Problem parse(String json, String slug) {
        Object q;
        try {
            q = ((Map<?, ?>) ((Map<?, ?>) Json.parse(json)).get("data")).get("question");
        } catch (RuntimeException e) {
            throw paste("LeetCode's answer wasn't in the expected form.");
        }
        if (!(q instanceof Map)) throw new IllegalArgumentException("LeetCode has no question called '" + slug + "'.");
        Map<?, ?> m = (Map<?, ?>) q;
        if (m.get("content") == null) throw paste("The statement isn't public"
            + (Boolean.TRUE.equals(m.get("isPaidOnly")) ? " (Premium question)." : "."));

        Problem p = new Problem();
        String id = String.valueOf(m.get("questionFrontendId"));
        p.number = id.matches("\\d+") ? Integer.parseInt(id) : 0;
        p.title = String.valueOf(m.get("title"));
        p.slug = slug;
        p.difficulty = String.valueOf(m.get("difficulty"));
        p.statement = Problem.htmlToText((String) m.get("content"));
        if (m.get("codeSnippets") instanceof List)
            for (Object s : (List<?>) m.get("codeSnippets"))
                if ("java".equals(((Map<?, ?>) s).get("langSlug"))) p.stub = Problem.clean((String) ((Map<?, ?>) s).get("code"));
        if (p.stub.isEmpty()) throw new IllegalArgumentException("'" + slug + "' has no Java version on LeetCode.");
        p.examples = Problem.examples(p.statement);

        // LeetCode also lists the raw example inputs; use them wherever the prose didn't parse.
        List<?> raw = m.get("exampleTestcaseList") instanceof List ? (List<?>) m.get("exampleTestcaseList") : List.of();
        for (int i = 0; i < raw.size(); i++) {
            if (i < p.examples.size() && p.examples.get(i).usable()) continue;
            List<Cases.Arg> args = new ArrayList<>();
            for (String line : String.valueOf(raw.get(i)).split("\\R")) if (!line.isBlank()) args.add(new Cases.Arg(null, line));
            Problem.Example e = new Problem.Example(args, i < p.examples.size() ? p.examples.get(i).output : "");
            if (i < p.examples.size()) p.examples.set(i, e); else p.examples.add(e);
        }
        return p;
    }

    private static IllegalStateException paste(String why) {
        return new IllegalStateException(why + "\nInstead, copy the question and its Java stub into a file and run: ./lc new that-file.txt");
    }
}
