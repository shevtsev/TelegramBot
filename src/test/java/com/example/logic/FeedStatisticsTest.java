package com.example.logic;

import com.example.feed.FeedItem;
import com.example.feed.NewsReader;
import com.example.storage.Feed;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Тесты сбора статистики новостей по лентам.
 */
public class FeedStatisticsTest {

        /**
         * Текущий момент времени в тестах.
         */
        private static final Instant NOW = Instant.parse("2024-06-08T12:00:00Z");

        /**
         * Ссылка на тестовую ленту.
         */
        private static final String FEED_URL = "https://habr.com/rss";

        /**
         * Ссылка на ленту, которую не удаётся прочитать.
         */
        private static final String BROKEN_URL = "https://broken.com/rss";

        /**
         * Создаёт новость с датой публикации daysAgo дней назад.
         */
        private static FeedItem news(String title, int daysAgo) {
                String pubDate = java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME
                                .format(NOW.minusSeconds(daysAgo * 24L * 3600)
                                                .atOffset(ZoneOffset.UTC));
                return new FeedItem(title, "https://example.com/1", pubDate);
        }

        /**
         * Создаёт сбор статистики с фиксированными часами: BROKEN_URL прочитать
         * нельзя, остальные ссылки возвращают указанные новости.
         */
        private static FeedStatistics statistics(List<FeedItem> items) {
                NewsReader reader = url -> {
                        if (url.equals(BROKEN_URL)) {
                                throw new IOException("Лента недоступна");
                        }
                        return items;
                };
                return new FeedStatistics(reader, Clock.fixed(NOW, ZoneOffset.UTC));
        }

        /**
         * Тестирование подсчёта новостей за период: старые новости и новости
         * без даты не учитываются.
         */
        @Test
        void testCountsNewsWithinPeriod() {
                List<FeedItem> items = List.of(
                                news("Вышла новая версия Java", 1),
                                news("Как устроен RSS", 5),
                                news("Старые новости Java", 10),
                                new FeedItem("Без даты", "https://example.com/2", ""));
                String stats = statistics(items)
                                .collect(List.of(new Feed("Хабр", FEED_URL)), 7);
                Assertions.assertEquals("Статистика за 7 дней:\n"
                                + "Хабр — 2 новости. Самые частые слова: java, rss, версия, вышла, как",
                                stats);
        }

        /**
         * Тестирование того, что в статистике выводятся все подписки, включая
         * ленты без новостей за период и нечитаемые ленты.
         */
        @Test
        void testShowsAllFeeds() {
                List<Feed> feeds = List.of(
                                new Feed("Хабр", FEED_URL),
                                new Feed("Пустая", "https://empty.com/rss"),
                                new Feed("Битая", BROKEN_URL));
                String stats = statistics(List.of(news("Релиз Java", 1))).collect(feeds, 7);
                Assertions.assertEquals("Статистика за 7 дней:\n"
                                + "Хабр — 1 новость. Самые частые слова: java, релиз\n"
                                + "Пустая — 1 новость. Самые частые слова: java, релиз\n"
                                + "Битая — не удалось прочитать ленту", stats);
        }

        /**
         * Тестирование ленты, все новости которой старше периода.
         */
        @Test
        void testFeedWithoutNewsInPeriod() {
                String stats = statistics(List.of(news("Старая новость", 30)))
                                .collect(List.of(new Feed("Хабр", FEED_URL)), 7);
                Assertions.assertEquals("Статистика за 7 дней:\n"
                                + "Хабр — новостей за этот период нет", stats);
        }

        /**
         * Тестирование того, что слова считаются без учёта регистра и
         * сортируются по частоте, а короткие слова не учитываются.
         */
        @Test
        void testTopWordsIgnoreCaseAndShortWords() {
                List<FeedItem> items = List.of(
                                news("Java и Java", 1),
                                news("Java в действии", 2));
                String stats = statistics(items)
                                .collect(List.of(new Feed("Хабр", FEED_URL)), 7);
                Assertions.assertEquals("Статистика за 7 дней:\n"
                                + "Хабр — 2 новости. Самые частые слова: java, действии",
                                stats);
        }

        /**
         * Тестирование ленты без названия: в статистике показывается ссылка.
         */
        @Test
        void testFeedWithoutNameShowsUrl() {
                String stats = statistics(List.of(news("Релиз", 1)))
                                .collect(List.of(new Feed("", FEED_URL)), 1);
                Assertions.assertEquals("Статистика за 1 день:\n"
                                + FEED_URL + " — 1 новость. Самые частые слова: релиз", stats);
        }
}
