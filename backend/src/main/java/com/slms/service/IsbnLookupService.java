package com.slms.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.slms.dto.BookDtos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Auto-fills book metadata from Open Library. Any network problem returns
 * found=false so the librarian simply types the fields by hand - the catalogue
 * must never depend on an external service being reachable.
 */
@Service
public class IsbnLookupService {

    private static final Logger log = LoggerFactory.getLogger(IsbnLookupService.class);
    private static final Pattern YEAR = Pattern.compile("(1[4-9]\\d{2}|20\\d{2})");

    private final RestClient client;
    private final boolean enabled;
    private final ObjectMapper objectMapper;

    public IsbnLookupService(@Value("${app.openlibrary.base-url:https://openlibrary.org}") String baseUrl,
                             @Value("${app.openlibrary.enabled:true}") boolean enabled,
                             RestTemplateBuilder builder, ObjectMapper objectMapper) {
        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(new org.springframework.http.client.SimpleClientHttpRequestFactory() {
                    {
                        setConnectTimeout(Duration.ofSeconds(3));
                        setReadTimeout(Duration.ofSeconds(4));
                    }
                })
                .build();
        this.enabled = enabled;
        this.objectMapper = objectMapper;
        // Touch the builder so a misconfigured bean is visible at startup rather than mid-demo.
        builder.build();
    }

    public BookDtos.IsbnLookupResponse lookup(String rawIsbn) {
        String isbn = BookService.normaliseIsbn(rawIsbn);
        if (isbn == null || !(isbn.length() == 10 || isbn.length() == 13)) {
            throw com.slms.exception.ApiException.badRequest("Enter a 10 or 13 digit ISBN");
        }
        BookDtos.IsbnLookupResponse miss = new BookDtos.IsbnLookupResponse(false, "openlibrary",
                isbn, null, null, null, null, null, null, null, null, null);
        if (!enabled) {
            return miss;
        }
        try {
            String body = client.get().uri("/isbn/{isbn}.json", isbn).retrieve().body(String.class);
            if (body == null) {
                return miss;
            }
            JsonNode node = objectMapper.readTree(body);
            String title = text(node, "title");
            if (title == null) {
                return miss;
            }
            String subtitle = text(node, "subtitle");
            String publisher = first(node, "publishers");
            Integer year = parseYear(text(node, "publish_date"));
            Integer pages = node.hasNonNull("number_of_pages") ? node.get("number_of_pages").asInt() : null;
            String authors = authors(node);
            String coverUrl = "https://covers.openlibrary.org/b/isbn/" + isbn + "-L.jpg";
            String description = description(node);
            return new BookDtos.IsbnLookupResponse(true, "openlibrary", isbn, title, subtitle, authors,
                    publisher, year, pages, "English", coverUrl, description);
        } catch (RestClientException ex) {
            log.info("Open Library lookup failed for {} - falling back to manual entry ({})",
                    isbn, ex.getMessage());
            return miss;
        } catch (Exception ex) {
            log.warn("Unexpected ISBN lookup error for {}", isbn, ex);
            return miss;
        }
    }

    private String authors(JsonNode node) {
        List<String> names = new ArrayList<>();
        JsonNode authors = node.get("authors");
        if (authors != null && authors.isArray()) {
            for (JsonNode author : authors) {
                String key = text(author, "key");
                if (key == null) {
                    continue;
                }
                try {
                    String body = client.get().uri(key + ".json").retrieve().body(String.class);
                    if (body != null) {
                        String name = text(objectMapper.readTree(body), "name");
                        if (name != null) {
                            names.add(name);
                        }
                    }
                } catch (Exception ex) {
                    log.debug("Author lookup failed for {}: {}", key, ex.getMessage());
                }
                if (names.size() >= 3) {
                    break;
                }
            }
        }
        return names.isEmpty() ? "Unknown" : String.join(", ", names);
    }

    private String description(JsonNode node) {
        JsonNode description = node.get("description");
        if (description == null) {
            return null;
        }
        String value = description.isTextual() ? description.asText() : text(description, "value");
        return value != null && value.length() > 2000 ? value.substring(0, 2000) : value;
    }

    private String first(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isArray() || value.isEmpty()) {
            return null;
        }
        return value.get(0).asText();
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private Integer parseYear(String publishDate) {
        if (publishDate == null) {
            return null;
        }
        Matcher matcher = YEAR.matcher(publishDate);
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : null;
    }
}
