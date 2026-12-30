package com.lemon.erp.modules.ai.service;

import com.lemon.erp.modules.ai.AiProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * 分层 Markdown 软件知识库服务：
 * <ul>
 *   <li>启动时自动加载 {@code classpath*:ai-knowledge/*.md}；若配置了 {@code lemon.ai.knowledge-path}，同名文件优先使用外部目录版本并合并新增文件</li>
 *   <li>L0（{@code 00-overview.md}）：常驻注入系统提示词，切换任意大模型自动生效</li>
 *   <li>L1（全部 {@code *.md} 按 {@code ## / ###} 标题切片）：通过检索工具按需加载，兼顾准确率与 token 成本</li>
 * </ul>
 */
@Slf4j
@Service
public class AiKnowledgeService {

    private static final String CLASSPATH_PATTERN = "classpath*:ai-knowledge/*.md";
    private static final String OVERVIEW_FILE = "00-overview.md";
    private static final int MAX_OVERVIEW_CHARS = 3500;
    private static final int MAX_SECTION_CHARS = 1600;

    private final String overview;
    private final List<KnowledgeSection> sections;
    private final List<String> documentNames;

    public AiKnowledgeService(AiProperties props) {
        Map<String, String> docs = loadDocuments(props.getKnowledgePath());
        this.documentNames = List.copyOf(docs.keySet());
        String rawOverview = docs.getOrDefault(OVERVIEW_FILE, "");
        this.overview = rawOverview.length() > MAX_OVERVIEW_CHARS
                ? rawOverview.substring(0, MAX_OVERVIEW_CHARS)
                : rawOverview;
        List<KnowledgeSection> parsed = new ArrayList<>();
        for (Map.Entry<String, String> entry : docs.entrySet()) {
            parsed.addAll(splitSections(entry.getKey(), entry.getValue()));
        }
        this.sections = List.copyOf(parsed);
        log.info("AI Markdown 知识库加载完成：{} 份文档，{} 个知识章节", documentNames.size(), sections.size());
    }

    /** L0 常驻概览（注入系统提示词，切换任意模型自动生效） */
    public String overview() {
        return overview;
    }

    /** 已加载的知识库文件名列表 */
    public List<String> documentNames() {
        return documentNames;
    }

    /** 按关键词与中英文词元检索最相关的知识章节 */
    public List<SearchHit> search(String query, int limit) {
        int max = Math.max(1, Math.min(limit, 8));
        if (!StringUtils.hasText(query)) {
            return sections.stream().limit(max)
                    .map(s -> new SearchHit(s.doc(), s.heading(), truncate(s.content())))
                    .toList();
        }
        String normalizedQuery = normalize(query);
        Set<String> tokens = extractTokens(normalizedQuery);
        List<Scored> scored = new ArrayList<>();
        for (KnowledgeSection s : sections) {
            int score = score(s, normalizedQuery, tokens);
            if (score > 0) {
                scored.add(new Scored(s, score));
            }
        }
        if (scored.isEmpty()) {
            // 无精确命中时返回概览与初始化指南的前几节作为兜底
            return sections.stream().limit(Math.min(3, max))
                    .map(s -> new SearchHit(s.doc(), s.heading(), truncate(s.content())))
                    .toList();
        }
        return scored.stream()
                .sorted(Comparator.comparingInt(Scored::score).reversed())
                .limit(max)
                .map(sc -> new SearchHit(sc.section().doc(), sc.section().heading(), truncate(sc.section().content())))
                .toList();
    }

    private static Map<String, String> loadDocuments(String externalPath) {
        Map<String, String> docs = new LinkedHashMap<>();
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        try {
            Resource[] resources = resolver.getResources(CLASSPATH_PATTERN);
            List<Resource> sorted = Stream.of(resources)
                    .filter(r -> r.getFilename() != null)
                    .sorted(Comparator.comparing(Resource::getFilename))
                    .toList();
            for (Resource r : sorted) {
                try (InputStream in = r.getInputStream()) {
                    docs.put(r.getFilename(), new String(in.readAllBytes(), StandardCharsets.UTF_8));
                }
            }
        } catch (IOException e) {
            log.warn("加载内置 AI Markdown 知识库失败", e);
        }
        if (StringUtils.hasText(externalPath)) {
            Path dir = Path.of(externalPath.trim());
            if (Files.isDirectory(dir)) {
                try (Stream<Path> stream = Files.list(dir)) {
                    stream.filter(Files::isRegularFile)
                            .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".md"))
                            .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                            .forEach(p -> {
                                try {
                                    docs.put(p.getFileName().toString(), Files.readString(p, StandardCharsets.UTF_8));
                                } catch (IOException e) {
                                    log.warn("读取外部 AI 知识库文件失败：{}", p, e);
                                }
                            });
                } catch (IOException e) {
                    log.warn("扫描外部 AI 知识库目录失败：{}", dir, e);
                }
            } else {
                log.warn("外部 AI 知识库目录不存在：{}", dir);
            }
        }
        return docs;
    }

    private static List<KnowledgeSection> splitSections(String docName, String markdown) {
        List<KnowledgeSection> out = new ArrayList<>();
        if (!StringUtils.hasText(markdown)) {
            return out;
        }
        String docTitle = docName;
        String currentHeading = docName;
        StringBuilder body = new StringBuilder();
        for (String rawLine : markdown.replace("\r\n", "\n").split("\n")) {
            String trimmed = rawLine.trim();
            if (trimmed.startsWith("# ")) {
                docTitle = trimmed.substring(2).trim();
                if (body.isEmpty()) {
                    currentHeading = docTitle;
                }
            } else if (trimmed.startsWith("## ") || trimmed.startsWith("### ")) {
                flush(out, docName, currentHeading, body);
                String headingText = trimmed.replaceFirst("^#{2,3}\\s+", "").trim();
                currentHeading = docTitle + " / " + headingText;
                body.setLength(0);
            } else {
                if (!body.isEmpty() || !trimmed.isEmpty()) {
                    body.append(rawLine).append('\n');
                }
            }
        }
        flush(out, docName, currentHeading, body);
        return out;
    }

    private static void flush(List<KnowledgeSection> out, String docName, String heading, StringBuilder body) {
        String content = body.toString().trim();
        if (!content.isEmpty()) {
            out.add(new KnowledgeSection(docName, heading, content, normalize(heading), normalize(content)));
        }
    }

    private static int score(KnowledgeSection section, String normalizedQuery, Set<String> tokens) {
        int score = 0;
        if (section.headingNorm().contains(normalizedQuery)) {
            score += 40;
        }
        if (section.contentNorm().contains(normalizedQuery)) {
            score += 20;
        }
        for (String token : tokens) {
            int weight = token.length() >= 3 ? 6 : 3;
            if (section.headingNorm().contains(token)) {
                score += weight * 3;
            }
            if (section.contentNorm().contains(token)) {
                score += weight;
            }
        }
        return score;
    }

    private static String normalize(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT).trim();
    }

    /** 同时提取英文单词/路径片段与中文二元组（bigram），无需额外分词依赖 */
    private static Set<String> extractTokens(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        StringBuilder word = new StringBuilder();
        StringBuilder cjk = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9') || ch == '_' || ch == '-' || ch == '/') {
                flushCjk(cjk, tokens);
                word.append(ch);
            } else if (Character.UnicodeScript.of(ch) == Character.UnicodeScript.HAN) {
                flushWord(word, tokens);
                cjk.append(ch);
            } else {
                flushWord(word, tokens);
                flushCjk(cjk, tokens);
            }
        }
        flushWord(word, tokens);
        flushCjk(cjk, tokens);
        return tokens;
    }

    private static void flushWord(StringBuilder word, Set<String> tokens) {
        if (word.length() >= 2) {
            tokens.add(word.toString());
        }
        word.setLength(0);
    }

    private static void flushCjk(StringBuilder cjk, Set<String> tokens) {
        int len = cjk.length();
        if (len == 1) {
            tokens.add(cjk.toString());
        } else if (len >= 2) {
            if (len <= 6) {
                tokens.add(cjk.toString());
            }
            for (int i = 0; i < len - 1; i++) {
                tokens.add(cjk.substring(i, i + 2));
            }
        }
        cjk.setLength(0);
    }

    private static String truncate(String content) {
        return content.length() > MAX_SECTION_CHARS ? content.substring(0, MAX_SECTION_CHARS) + "..." : content;
    }

    private record KnowledgeSection(String doc, String heading, String content, String headingNorm, String contentNorm) {
    }

    private record Scored(KnowledgeSection section, int score) {
    }

    public record SearchHit(String doc, String heading, String content) {
    }
}
