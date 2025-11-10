// app/src/main/java/org/example/Config.java

package org.example;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public record Config(List<String> contactPoints, String user, String password, String keyspace) {

    public static Config load(String path) throws IOException {
        Map<String, String> kv = new LinkedHashMap<>();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(path), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.strip();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int idx = line.indexOf(':');
                if (idx < 0) continue;
                String k = line.substring(0, idx).trim().toLowerCase();
                String v = line.substring(idx + 1).trim();
                kv.put(k, v);
            }
        }
        String cps = kv.getOrDefault("contactpoint", "127.0.0.1");
        List<String> contactPoints = Arrays.stream(cps.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
        String user = kv.getOrDefault("user", "").trim();
        String pwd  = kv.getOrDefault("password", "").trim();
        String ks   = kv.getOrDefault("keyspace", "shop").trim();
        return new Config(contactPoints, user, pwd, ks);
    }
}
