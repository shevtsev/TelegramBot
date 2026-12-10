package com.example.logic;

import com.example.feed.FeedItem;
import com.example.feed.NewsReader;
import com.example.storage.Feed;
import java.io.IOException;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Собирает статистику новостей по лентам пользователя: сколько новостей
 * вышло в каждой ленте за период и какие слова встречаются в заголовках
 * чаще всего. Статистика собирается заново при каждом запросе: ленты
 * читаются снова, новости нигде не хранятся.
 */
public class FeedStatistics {

    /**
     * Максимальное количество самых частых слов в статистике ленты.
     */
    private static final int MAX_TOP_WORDS = 5;

    /**
     * Минимальная длина слова, которое участвует в статистике.
     */
    private static final int MIN_WORD_LENGTH = 3;

    /**
     * Чтение новостей из лент.
     */
    private final NewsReader reader;

    /**
     * Часы для определения текущего момента.
     */
    private final Clock clock;

    /**
     * Создаёт сбор статистики с чтением новостей из лент и часами.
     */
    public FeedStatistics(NewsReader reader, Clock clock) {
        this.reader = reader;
        this.clock = clock;
    }

    /**
     * Возвращает статистику по указанным лентам за последние days дней:
     * по строке на каждую ленту, включая ленты без новостей за период.
     */
    public String collect(List<Feed> feeds, int days) {
        List<String> lines = new ArrayList<>();
        lines.add("Статистика за " + days + " " + dayWord(days) + ":");
        ZonedDateTime since = ZonedDateTime.now(clock).minusDays(days);
        for (Feed feed : feeds) {
            lines.add(feedLine(feed, since));
        }
        return String.join("\n", lines);
    }

    /**
     * Возвращает строку статистики одной ленты: количество новостей,
     * опубликованных не раньше since, и самые частые слова их заголовков.
     */
    private String feedLine(Feed feed, ZonedDateTime since) {
        String name = feed.name().isEmpty() ? feed.url() : feed.name();
        List<FeedItem> items;
        try {
            items = reader.read(feed.url());
        } catch (IOException e) {
            return name + " — не удалось прочитать ленту";
        }
        List<String> titles = new ArrayList<>();
        for (FeedItem item : items) {
            ZonedDateTime published = parseDate(item.getPubDate());
            if (published != null && !published.isBefore(since)) {
                titles.add(item.getTitle());
            }
        }
        if (titles.isEmpty()) {
            return name + " — новостей за этот период нет";
        }
        String line = name + " — " + titles.size() + " " + newsWord(titles.size());
        List<String> words = topWords(titles);
        if (!words.isEmpty()) {
            line += ". Самые частые слова: " + String.join(", ", words);
        }
        return line;
    }

    /**
     * Возвращает дату публикации новости в формате RSS или null, если дату
     * не удалось разобрать.
     */
    private ZonedDateTime parseDate(String pubDate) {
        try {
            return ZonedDateTime.parse(pubDate, DateTimeFormatter.RFC_1123_DATE_TIME);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * Возвращает самые частые слова заголовков: слова от трёх букв без
     * учёта регистра, не больше MAX_TOP_WORDS штук.
     */
    private List<String> topWords(List<String> titles) {
        Map<String, Integer> counts = new HashMap<>();
        for (String title : titles) {
            for (String word : title.toLowerCase().split("[^\\p{L}\\p{N}]+")) {
                if (word.length() >= MIN_WORD_LENGTH) {
                    counts.merge(word, 1, Integer::sum);
                }
            }
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(MAX_TOP_WORDS)
                .map(Map.Entry::getKey)
                .toList();
    }

    /**
     * Возвращает слово "день" в нужной форме: 1 день, 2 дня, 5 дней.
     */
    private static String dayWord(int days) {
        return switch (days % 10) {
            case 1 -> days % 100 == 11 ? "дней" : "день";
            case 2, 3, 4 -> days % 100 >= 12 && days % 100 <= 14 ? "дней" : "дня";
            default -> "дней";
        };
    }

    /**
     * Возвращает слово "новость" в нужной форме: 1 новость, 2 новости,
     * 5 новостей.
     */
    private static String newsWord(int count) {
        return switch (count % 10) {
            case 1 -> count % 100 == 11 ? "новостей" : "новость";
            case 2, 3, 4 -> count % 100 >= 12 && count % 100 <= 14 ? "новостей" : "новости";
            default -> "новостей";
        };
    }
}
