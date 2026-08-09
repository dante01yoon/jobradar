package com.jobradar.analytics;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class SkillExtractor {

    private static final Map<String, Set<String>> DICTIONARY = dictionary();

    public Set<String> extract(String title, String description) {
        String text = ((title == null ? "" : title) + " "
                        + (description == null ? "" : description))
                .toLowerCase(Locale.ROOT);
        Set<String> matches = new LinkedHashSet<>();
        DICTIONARY.forEach((canonical, aliases) -> {
            if (aliases.stream().anyMatch(alias -> containsToken(text, alias))) {
                matches.add(canonical);
            }
        });
        return Set.copyOf(matches);
    }

    private static boolean containsToken(String text, String alias) {
        return Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(alias)
                        + "(?![\\p{L}\\p{N}])")
                .matcher(text)
                .find();
    }

    private static Map<String, Set<String>> dictionary() {
        Map<String, Set<String>> values = new LinkedHashMap<>();
        values.put("Java", Set.of("java"));
        values.put("Kotlin", Set.of("kotlin"));
        values.put("Spring Boot", Set.of("spring boot", "springboot"));
        values.put("Spring", Set.of("spring framework", "spring mvc"));
        values.put("Kafka", Set.of("kafka", "apache kafka"));
        values.put("Redis", Set.of("redis"));
        values.put("MySQL", Set.of("mysql"));
        values.put("PostgreSQL", Set.of("postgresql", "postgres"));
        values.put("Elasticsearch", Set.of("elasticsearch", "elastic search"));
        values.put("AWS", Set.of("aws", "amazon web services"));
        values.put("GCP", Set.of("gcp", "google cloud platform"));
        values.put("Kubernetes", Set.of("kubernetes", "k8s"));
        values.put("Docker", Set.of("docker"));
        values.put("Terraform", Set.of("terraform"));
        values.put("React", Set.of("react", "react.js", "reactjs"));
        values.put("TypeScript", Set.of("typescript"));
        values.put("JavaScript", Set.of("javascript"));
        values.put("Node.js", Set.of("node.js", "nodejs"));
        values.put("Python", Set.of("python"));
        values.put("Go", Set.of("golang", "go"));
        values.put("Rust", Set.of("rust"));
        values.put("C#", Set.of("c#", "csharp"));
        values.put("C++", Set.of("c++", "cpp"));
        return Map.copyOf(values);
    }
}
