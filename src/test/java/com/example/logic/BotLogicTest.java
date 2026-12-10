package com.example.logic;

import com.example.feed.FeedItem;
import com.example.storage.Feed;
import com.example.storage.MemoryStorage;
import com.example.storage.Storage;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Тесты для логики работы бота
 */
public class BotLogicTest {

        /**
         * Идентификатор первого пользователя.
         */
        private static final long USER_ID = 1;

        /**
         * Идентификатор второго пользователя.
         */
        private static final long OTHER_USER_ID = 2;

        /**
         * Ссылка на тестовую ленту.
         */
        private static final String FEED_URL = "https://habr.com/rss";

        /**
         * Ссылка на ленту, которую не удаётся прочитать.
         */
        private static final String BROKEN_URL = "https://broken.com/rss";

        /**
         * Ссылка на ленту без новостей.
         */
        private static final String EMPTY_URL = "https://empty.com/rss";

        /**
         * Название тестовой ленты.
         */
        private static final String FEED_NAME = "Хабр";

        /**
         * Ссылка на вторую тестовую ленту.
         */
        private static final String OTHER_URL = "https://example.com/rss";

        /**
         * Название второй тестовой ленты.
         */
        private static final String OTHER_NAME = "Хабр 2";

        /**
         * Данные кнопки "Показать ещё".
         */
        private static final String MORE_DATA = "more";

        /**
         * Новости тестовой ленты.
         */
        private final List<FeedItem> NEWS = List.of(
                        new FeedItem("Первая", "https://example.com/1", ""),
                        new FeedItem("Вторая", "https://example.com/2", ""),
                        new FeedItem("Третья", "https://example.com/3", ""),
                        new FeedItem("Четвёртая", "https://example.com/4", ""),
                        new FeedItem("Пятая", "https://example.com/5", ""));

        /**
         * Новости для проверки поиска по заголовкам и описаниям.
         */
        private final List<FeedItem> SEARCH_NEWS = List.of(
                        new FeedItem("Вышла Java 25", "https://example.com/java", "",
                                        "Новая версия языка программирования"),
                        new FeedItem("Kotlin обновился", "https://example.com/kotlin", ""),
                        new FeedItem("Сборка Gradle вышла", "https://example.com/gradle", ""),
                        new FeedItem("Новости футбола", "https://example.com/football", ""));

        /**
         * Хранилище данных пользователей для тестов.
         */
        private Storage storage;

        /**
         * Логика бота с тестовым хранилищем и тестовой лентой: ссылки не на
         * https и BROKEN_URL прочитать нельзя.
         */
        private BotLogic botLogic;

        /**
         * Создаёт пустое хранилище и новую логику бота перед каждым тестом.
         */
        @BeforeEach
        void setUp() {
                storage = new MemoryStorage();
                botLogic = new BotLogic(storage, url -> {
                        if (!url.startsWith("https://") || url.equals(BROKEN_URL)) {
                                throw new IOException("Лента недоступна");
                        }
                        return url.equals(EMPTY_URL) ? List.of() : NEWS;
                });
        }

        /**
         * Возвращает текст ответа бота на сообщение пользователя.
         */
        private String textAnswer(long userId, String message) {
                return botLogic.userAnswer(userId, message).text();
        }

        /**
         * Тестирование добавления, просмотра и удаления ленты.
         */
        @Test
        void testAddListRemove() {
                Assertions.assertEquals("Лента добавлена",
                                textAnswer(USER_ID, "/add " + FEED_URL));
                Assertions.assertEquals("1. " + FEED_URL,
                                textAnswer(USER_ID, "/list"));
                Assertions.assertEquals("Лента удалена",
                                textAnswer(USER_ID, "/remove " + FEED_URL));
                Assertions.assertEquals("Подписок пока нет. Добавь ленту командой /add <url>",
                                textAnswer(USER_ID, "/list"));
        }

        /**
         * Тестирование того, что ленту, которую не удаётся прочитать, нельзя
         * добавить.
         */
        @Test
        void testAddFeedThatCannotBeRead() {
                Assertions.assertEquals("Не удалось найти рассылку",
                                textAnswer(USER_ID, "/add " + BROKEN_URL));
                Assertions.assertEquals("Подписок пока нет. Добавь ленту командой /add <url>",
                                textAnswer(USER_ID, "/list"));
        }

        /**
         * Тестирование показа ленты с названием в списке лент.
         */
        @Test
        void testListShowsFeedName() {
                storage.add(USER_ID, new Feed("Хабр", FEED_URL));
                Assertions.assertEquals("1. Хабр — " + FEED_URL, textAnswer(USER_ID, "/list"));
        }

        /**
         * Тестирование того, что у разных пользователей разные списки лент.
         */
        @Test
        void testUsersHaveSeparateSubscriptions() {
                botLogic.userAnswer(USER_ID, "/add " + FEED_URL);
                Assertions.assertEquals("Подписок пока нет. Добавь ленту командой /add <url>",
                                textAnswer(OTHER_USER_ID, "/list"));
                Assertions.assertEquals("Такой ленты нет в списке",
                                textAnswer(OTHER_USER_ID, "/remove " + FEED_URL));
                Assertions.assertEquals("1. " + FEED_URL, textAnswer(USER_ID, "/list"));
        }

        /**
         * Тестирование ошибок при добавлении ленты.
         */
        @Test
        void testAddErrors() {
                Assertions.assertEquals("Не удалось найти рассылку", textAnswer(USER_ID, "/add habr"));
                botLogic.userAnswer(USER_ID, "/add " + FEED_URL);
                Assertions.assertEquals("Эта лента уже есть в списке",
                                textAnswer(USER_ID, "/add " + FEED_URL));
                Assertions.assertEquals("1. " + FEED_URL, textAnswer(USER_ID, "/list"));
        }

        /**
         * Тестирование того, что удаляется только выбранная лента.
         */
        @Test
        void testRemoveOnlyChosenFeed() {
                String otherUrl = "https://example.com/rss";
                botLogic.userAnswer(USER_ID, "/add " + FEED_URL);
                botLogic.userAnswer(USER_ID, "/add " + otherUrl);
                Assertions.assertEquals("Лента удалена", textAnswer(USER_ID, "/remove " + FEED_URL));
                Assertions.assertEquals("1. " + otherUrl, textAnswer(USER_ID, "/list"));
        }

        /**
         * Тестирование ошибок при удалении ленты.
         */
        @Test
        void testRemoveErrors() {
                Assertions.assertEquals("Какую ленту удалить?",
                                textAnswer(USER_ID, "/remove"));
                Assertions.assertEquals("Такой ленты нет в списке",
                                textAnswer(USER_ID, "/remove " + FEED_URL));
                Assertions.assertEquals("Такой ленты нет в списке",
                                textAnswer(USER_ID, "/remove " + FEED_NAME));
        }

        /**
         * Тестирование удаления ленты по названию (без учёта регистра).
         */
        @Test
        void testRemoveByName() {
                storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                storage.add(USER_ID, new Feed(OTHER_NAME, OTHER_URL));
                Assertions.assertEquals("Лента удалена",
                                textAnswer(USER_ID, "/remove " + FEED_NAME.toLowerCase()));
                Assertions.assertEquals("1. " + OTHER_NAME + " — " + OTHER_URL,
                                textAnswer(USER_ID, "/list"));
                Assertions.assertEquals("Лента удалена",
                                textAnswer(USER_ID, "/remove " + OTHER_NAME));
                Assertions.assertEquals("Подписок пока нет. Добавь ленту командой /add <url>",
                                textAnswer(USER_ID, "/list"));
        }

        /**
         * Тестирование обычного диалога добавления ленты: ссылка, затем название.
         */
        @Test
        void testAddDialog() {
                Assertions.assertEquals("Пришлите ссылку на ленту", textAnswer(USER_ID, "/add"));
                Assertions.assertEquals("Лента найдена. Как её назвать?",
                                textAnswer(USER_ID, FEED_URL));
                Assertions.assertEquals("Лента “" + FEED_NAME + "” добавлена",
                                textAnswer(USER_ID, FEED_NAME));
                Assertions.assertEquals("1. " + FEED_NAME + " — " + FEED_URL,
                                textAnswer(USER_ID, "/list"));
        }

        /**
         * Тестирование ошибки в диалоге: при неверной ссылке бот остаётся на шаге
         * ссылки, а /cancel отменяет добавление.
         */
        @Test
        void testAddDialogErrorAndCancel() {
                botLogic.userAnswer(USER_ID, "/add");
                Assertions.assertEquals("Не удалось найти рассылку. Пришлите ссылку ещё раз или /cancel",
                                textAnswer(USER_ID, "habr"));
                Assertions.assertEquals("Добавление отменено", textAnswer(USER_ID, "/cancel"));
                Assertions.assertEquals("Неизвестная команда. Список команд: /help",
                                textAnswer(USER_ID, FEED_URL));
                Assertions.assertEquals("Подписок пока нет. Добавь ленту командой /add <url>",
                                textAnswer(USER_ID, "/list"));
        }

        /**
         * Тестирование того, что после неверной ссылки диалог продолжается с того
         * же шага.
         */
        @Test
        void testAddDialogRetryUrl() {
                botLogic.userAnswer(USER_ID, "/add");
                botLogic.userAnswer(USER_ID, BROKEN_URL);
                Assertions.assertEquals("Лента найдена. Как её назвать?",
                                textAnswer(USER_ID, FEED_URL));
        }

        /**
         * Тестирование того, что ленту, которая уже есть в списке, нельзя добавить
         * через диалог, и диалог после этого завершается.
         */
        @Test
        void testAddDialogDuplicate() {
                botLogic.userAnswer(USER_ID, "/add " + FEED_URL);
                botLogic.userAnswer(USER_ID, "/add");
                Assertions.assertEquals("Эта лента уже есть в списке", textAnswer(USER_ID, FEED_URL));
                Assertions.assertEquals("Нечего отменять", textAnswer(USER_ID, "/cancel"));
        }

        /**
         * Тестирование двух пользователей на разных шагах диалога: один ждёт
         * название, другой ещё ждёт ссылку.
         */
        @Test
        void testAddDialogUsersOnDifferentSteps() {
                botLogic.userAnswer(USER_ID, "/add");
                botLogic.userAnswer(OTHER_USER_ID, "/add");
                botLogic.userAnswer(USER_ID, FEED_URL);
                Assertions.assertEquals("Не удалось найти рассылку. Пришлите ссылку ещё раз или /cancel",
                                textAnswer(OTHER_USER_ID, FEED_NAME));
                Assertions.assertEquals("Лента “" + FEED_NAME + "” добавлена",
                                textAnswer(USER_ID, FEED_NAME));
                Assertions.assertEquals("Подписок пока нет. Добавь ленту командой /add <url>",
                                textAnswer(OTHER_USER_ID, "/list"));
        }

        /**
         * Тестирование команды /cancel без начатого диалога.
         */
        @Test
        void testCancelWithoutDialog() {
                Assertions.assertEquals("Нечего отменять", textAnswer(USER_ID, "/cancel"));
        }

        /**
         * Тестирование пустого названия в диалоге: бот просит название ещё раз и
         * остаётся на том же шаге.
         */
        @Test
        void testAddDialogEmptyName() {
                botLogic.userAnswer(USER_ID, "/add");
                botLogic.userAnswer(USER_ID, FEED_URL);
                Assertions.assertEquals("Название не может быть пустым. Как назвать ленту?",
                                textAnswer(USER_ID, "   "));
                Assertions.assertEquals("Лента “" + FEED_NAME + "” добавлена",
                                textAnswer(USER_ID, FEED_NAME));
        }

        /**
         * Тестирование повторного названия в диалоге: название, которое уже есть у
         * другой ленты (в любом регистре), не принимается, и бот ждёт другое.
         */
        @Test
        void testAddDialogRepeatedName() {
                storage.add(USER_ID, new Feed(FEED_NAME, OTHER_URL));
                botLogic.userAnswer(USER_ID, "/add");
                botLogic.userAnswer(USER_ID, FEED_URL);
                String error = "Лента с таким названием уже есть. Пришлите другое название или /cancel";
                Assertions.assertEquals(error, textAnswer(USER_ID, FEED_NAME));
                Assertions.assertEquals(error, textAnswer(USER_ID, FEED_NAME.toLowerCase()));
                Assertions.assertEquals("Лента “" + OTHER_NAME + "” добавлена",
                                textAnswer(USER_ID, OTHER_NAME));
                Assertions.assertEquals("1. " + FEED_NAME + " — " + OTHER_URL
                                + "\n2. " + OTHER_NAME + " — " + FEED_URL, textAnswer(USER_ID, "/list"));
        }

        /**
         * Тестирование первой страницы новостей: по умолчанию 3 новости и кнопка
         * "Показать ещё".
         */
        @Test
        void testLatestFirstPage() {
                Answer answer = botLogic.userAnswer(USER_ID, "/latest " + FEED_URL);
                Assertions.assertEquals("""
                                1. Первая — https://example.com/1
                                2. Вторая — https://example.com/2
                                3. Третья — https://example.com/3""", answer.text());
                Assertions.assertEquals(List.of(new Button("Показать ещё", MORE_DATA)),
                                answer.buttons());
        }

        /**
         * Тестирование просмотра новостей ленты по её названию (без учёта
         * регистра) и перехода на следующую страницу.
         */
        @Test
        void testLatestByName() {
                storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                Answer first = botLogic.userAnswer(USER_ID, "/latest " + FEED_NAME.toLowerCase());
                Assertions.assertEquals("""
                                1. Первая — https://example.com/1
                                2. Вторая — https://example.com/2
                                3. Третья — https://example.com/3""", first.text());
                Assertions.assertEquals(List.of(new Button("Показать ещё", MORE_DATA)),
                                first.buttons());
                Answer second = botLogic.callbackAnswer(USER_ID, MORE_DATA);
                Assertions.assertEquals("""
                                4. Четвёртая — https://example.com/4
                                5. Пятая — https://example.com/5""", second.text());
        }

        /**
         * Тестирование следующих страниц: после последней страницы кнопки нет.
         */
        @Test
        void testShowMore() {
                botLogic.userAnswer(USER_ID, "/latest " + FEED_URL);
                Answer second = botLogic.callbackAnswer(USER_ID, MORE_DATA);
                Assertions.assertEquals("""
                                4. Четвёртая — https://example.com/4
                                5. Пятая — https://example.com/5""", second.text());
                Assertions.assertTrue(second.buttons().isEmpty());
                Assertions.assertEquals("Больше новостей нет",
                                botLogic.callbackAnswer(USER_ID, MORE_DATA).text());
        }

        /**
         * Тестирование кнопки "Показать ещё" без выбранной ленты.
         */
        @Test
        void testShowMoreWithoutLatest() {
                Assertions.assertEquals("Сначала выберите ленту: /latest <url>",
                                botLogic.callbackAnswer(USER_ID, MORE_DATA).text());
        }

        /**
         * Тестирование ошибок команды /latest.
         */
        @Test
        void testLatestErrors() {
                Assertions.assertEquals("Новости какой ленты показать?",
                                textAnswer(USER_ID, "/latest"));
                Assertions.assertEquals("Не удалось прочитать ленту",
                                textAnswer(USER_ID, "/latest " + BROKEN_URL));
                Assertions.assertEquals("Не удалось прочитать ленту",
                                textAnswer(USER_ID, "/latest " + FEED_NAME));
                Assertions.assertEquals("В ленте нет новостей",
                                textAnswer(USER_ID, "/latest " + EMPTY_URL));
        }

        /**
         * Тестирование размера страницы.
         */
        @Test
        void testPageSize() {
                Assertions.assertEquals("Размер страницы изменён: 2",
                                textAnswer(USER_ID, "/pagesize 2"));
                Answer answer = botLogic.userAnswer(USER_ID, "/latest " + FEED_URL);
                Assertions.assertEquals("""
                                1. Первая — https://example.com/1
                                2. Вторая — https://example.com/2""", answer.text());
                Assertions.assertFalse(answer.buttons().isEmpty());
        }

        /**
         * Тестирование того, что размер страницы у каждого пользователя свой.
         */
        @Test
        void testPageSizeIsPerUser() {
                botLogic.userAnswer(USER_ID, "/pagesize 1");
                Assertions.assertEquals("""
                                1. Первая — https://example.com/1
                                2. Вторая — https://example.com/2
                                3. Третья — https://example.com/3""",
                                textAnswer(OTHER_USER_ID, "/latest " + FEED_URL));
        }

        /**
         * Тестирование ошибок команды /pagesize.
         */
        @Test
        void testPageSizeErrors() {
                String error = "Размер страницы должен быть числом от 1 до 20";
                Assertions.assertEquals("Сколько новостей показывать за раз? Пришлите число от 1 до 20",
                                textAnswer(USER_ID, "/pagesize"));
                Assertions.assertEquals("Действие отменено", textAnswer(USER_ID, "/cancel"));
                Assertions.assertEquals(error, textAnswer(USER_ID, "/pagesize abc"));
                Assertions.assertEquals(error, textAnswer(USER_ID, "/pagesize 0"));
                Assertions.assertEquals(error, textAnswer(USER_ID, "/pagesize 21"));
        }

        /**
         * Тестирование настроек рассылки по умолчанию: проверка лент каждые
         * 30 минут, тихие часы не настроены.
         */
        @Test
        void testDefaultSettings() {
                Assertions.assertEquals(
                                "Проверка лент: каждые 30 минут. Тихие часы: не настроены",
                                textAnswer(USER_ID, "/settings"));
        }

        /**
         * Тестирование установки интервала параметром: число в минутах и
         * интервал с единицей времени (s, m, h, d).
         */
        @Test
        void testIntervalWithParameter() {
                Assertions.assertEquals("Буду проверять ленты каждые 30 минут",
                                textAnswer(USER_ID, "/interval 30"));
                Assertions.assertEquals("Буду проверять ленты каждые 15 минут",
                                textAnswer(USER_ID, "/interval 15m"));
                Assertions.assertEquals("Буду проверять ленты каждые 2 часа",
                                textAnswer(USER_ID, "/interval 2h"));
                Assertions.assertEquals("Буду проверять ленты каждые 30 секунд",
                                textAnswer(USER_ID, "/interval 30s"));
                Assertions.assertEquals("Буду проверять ленты каждый день",
                                textAnswer(USER_ID, "/interval 1d"));
        }

        /**
         * Тестирование ошибок команды /interval.
         */
        @Test
        void testIntervalErrors() {
                String error = "Интервал должен быть от 1 секунды до 7 дней, например: 30, 15m, 2h, 1d";
                Assertions.assertEquals(error, textAnswer(USER_ID, "/interval abc"));
                Assertions.assertEquals(error, textAnswer(USER_ID, "/interval 0"));
                Assertions.assertEquals(error, textAnswer(USER_ID, "/interval 8d"));
                Assertions.assertEquals(error, textAnswer(USER_ID, "/interval -5"));
        }

        /**
         * Тестирование пошаговой установки интервала: бот спрашивает интервал
         * и сохраняет присланное значение.
         */
        @Test
        void testIntervalDialog() {
                Assertions.assertEquals(
                                "Как часто проверять ленты? Пришлите интервал, например: 30, 15m, 2h, 1d",
                                textAnswer(USER_ID, "/interval"));
                Assertions.assertEquals("Буду проверять ленты каждые 45 минут",
                                textAnswer(USER_ID, "45m"));
                Assertions.assertEquals(
                                "Проверка лент: каждые 45 минут. Тихие часы: не настроены",
                                textAnswer(USER_ID, "/settings"));
        }

        /**
         * Тестирование пошаговой настройки тихих часов: бот спрашивает час
         * начала, затем час конца.
         */
        @Test
        void testQuietDialog() {
                Assertions.assertEquals(
                                "С какого часа не присылать новости? Пришлите число от 0 до 23",
                                textAnswer(USER_ID, "/quiet"));
                Assertions.assertEquals("До какого часа?", textAnswer(USER_ID, "23"));
                Assertions.assertEquals("Не буду присылать новости с 23:00 до 08:00",
                                textAnswer(USER_ID, "8"));
                Assertions.assertEquals(
                                "Проверка лент: каждые 30 минут. Тихие часы: с 23:00 до 08:00",
                                textAnswer(USER_ID, "/settings"));
        }

        /**
         * Тестирование установки тихих часов параметрами и их отключения
         * командой /quiet off.
         */
        @Test
        void testQuietWithParametersAndOff() {
                Assertions.assertEquals("Не буду присылать новости с 22:00 до 07:00",
                                textAnswer(USER_ID, "/quiet 22 7"));
                Assertions.assertEquals("Тихие часы отключены",
                                textAnswer(USER_ID, "/quiet off"));
                Assertions.assertEquals(
                                "Проверка лент: каждые 30 минут. Тихие часы: не настроены",
                                textAnswer(USER_ID, "/settings"));
        }

        /**
         * Тестирование ошибок в диалоге тихих часов: бот остаётся на том же
         * шаге, а /cancel отменяет настройку.
         */
        @Test
        void testQuietErrorsAndCancel() {
                String hourError = "Пришлите час от 0 до 23 или /cancel";
                botLogic.userAnswer(USER_ID, "/quiet");
                Assertions.assertEquals(hourError, textAnswer(USER_ID, "abc"));
                Assertions.assertEquals(hourError, textAnswer(USER_ID, "24"));
                Assertions.assertEquals("До какого часа?", textAnswer(USER_ID, "23"));
                Assertions.assertEquals(hourError, textAnswer(USER_ID, "-1"));
                Assertions.assertEquals("Настройка отменена", textAnswer(USER_ID, "/cancel"));
                Assertions.assertEquals(
                                "Проверка лент: каждые 30 минут. Тихие часы: не настроены",
                                textAnswer(USER_ID, "/settings"));
        }

        /**
         * Тестирование ошибки команды /quiet с одним параметром.
         */
        @Test
        void testQuietOneParameterError() {
                Assertions.assertEquals(
                                "Укажите тихие часы двумя числами от 0 до 23: /quiet <с> <до>",
                                textAnswer(USER_ID, "/quiet 23"));
        }

        /**
         * Тестирование того, что настройки рассылки свои у каждого
         * пользователя, а установка тихих часов не сбрасывает интервал.
         */
        @Test
        void testSettingsArePerUser() {
                botLogic.userAnswer(USER_ID, "/interval 5m");
                botLogic.userAnswer(USER_ID, "/quiet 23 8");
                Assertions.assertEquals(
                                "Проверка лент: каждые 30 минут. Тихие часы: не настроены",
                                textAnswer(OTHER_USER_ID, "/settings"));
                Assertions.assertEquals(
                                "Проверка лент: каждые 5 минут. Тихие часы: с 23:00 до 08:00",
                                textAnswer(USER_ID, "/settings"));
        }

        /**
         * Тестирование пошагового показа новостей: бот спрашивает ленту и
         * показывает первую страницу её новостей.
         */
        @Test
        void testLatestDialog() {
                storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                Assertions.assertEquals("Новости какой ленты показать?",
                                textAnswer(USER_ID, "/latest"));
                Answer answer = botLogic.userAnswer(USER_ID, FEED_NAME);
                Assertions.assertEquals("""
                                1. Первая — https://example.com/1
                                2. Вторая — https://example.com/2
                                3. Третья — https://example.com/3""", answer.text());
                Assertions.assertEquals(List.of(new Button("Показать ещё", MORE_DATA)),
                                answer.buttons());
        }

        /**
         * Тестирование ошибки в диалоге показа новостей: при нечитаемой ленте
         * бот остаётся на том же шаге, а /cancel отменяет действие.
         */
        @Test
        void testLatestDialogErrorAndCancel() {
                botLogic.userAnswer(USER_ID, "/latest");
                Assertions.assertEquals("Не удалось прочитать ленту. Пришлите название ещё раз или /cancel",
                                textAnswer(USER_ID, "habr"));
                Assertions.assertEquals("Действие отменено", textAnswer(USER_ID, "/cancel"));
                Assertions.assertEquals("Неизвестная команда. Список команд: /help",
                                textAnswer(USER_ID, FEED_NAME));
        }

        /**
         * Тестирование пошагового удаления ленты: бот спрашивает ленту и
         * удаляет её по присланному названию.
         */
        @Test
        void testRemoveDialog() {
                storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                Assertions.assertEquals("Какую ленту удалить?",
                                textAnswer(USER_ID, "/remove"));
                Assertions.assertEquals("Лента удалена", textAnswer(USER_ID, FEED_NAME));
                Assertions.assertEquals("Подписок пока нет. Добавь ленту командой /add <url>",
                                textAnswer(USER_ID, "/list"));
        }

        /**
         * Тестирование ошибки в диалоге удаления: если такой ленты нет, бот
         * остаётся на том же шаге.
         */
        @Test
        void testRemoveDialogRetry() {
                storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                botLogic.userAnswer(USER_ID, "/remove");
                Assertions.assertEquals("Такой ленты нет в списке. Пришлите название ещё раз или /cancel",
                                textAnswer(USER_ID, OTHER_NAME));
                Assertions.assertEquals("Лента удалена", textAnswer(USER_ID, FEED_NAME));
        }

        /**
         * Тестирование пошагового переименования: бот показывает кнопки с
         * лентами, после выбора ленты ждёт новое название и меняет его,
         * ссылка ленты остаётся прежней.
         */
        @Test
        void testRenameDialog() {
                storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                storage.add(USER_ID, new Feed("", OTHER_URL));
                Answer answer = botLogic.userAnswer(USER_ID, "/rename");
                Assertions.assertEquals("Какую ленту переименовать?", answer.text());
                Assertions.assertEquals(List.of(
                                new Button(FEED_NAME, "rename-feed:0"),
                                new Button(OTHER_URL, "rename-feed:1")), answer.buttons());
                Assertions.assertEquals("Введите новое название.",
                                botLogic.callbackAnswer(USER_ID, "rename-feed:0").text());
                Assertions.assertEquals("Лента переименована в «Статьи с Хабра».",
                                textAnswer(USER_ID, "Статьи с Хабра"));
                Assertions.assertEquals(
                                List.of(new Feed("Статьи с Хабра", FEED_URL), new Feed("", OTHER_URL)),
                                storage.getAll(USER_ID));
        }

        /**
         * Тестирование переименования по названию из параметра команды: бот
         * сразу ждёт новое название.
         */
        @Test
        void testRenameByCommand() {
                storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                Assertions.assertEquals("Такой ленты нет в списке. Пришлите название ещё раз или /cancel",
                                textAnswer(USER_ID, "/rename НетТакойЛенты"));
                Assertions.assertEquals("Введите новое название.", textAnswer(USER_ID, "/rename хабр"));
                Assertions.assertEquals("Лента переименована в «Статьи с Хабра».",
                                textAnswer(USER_ID, "Статьи с Хабра"));
                Assertions.assertEquals(List.of(new Feed("Статьи с Хабра", FEED_URL)),
                                storage.getAll(USER_ID));
        }

        /**
         * Тестирование ошибок диалога переименования: неизвестная лента,
         * пустое и занятое название оставляют диалог на том же шаге, а
         * /cancel отменяет переименование. Своё прежнее название ленте
         * вернуть можно.
         */
        @Test
        void testRenameDialogErrors() {
                storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                storage.add(USER_ID, new Feed(OTHER_NAME, OTHER_URL));
                botLogic.userAnswer(USER_ID, "/rename");
                Assertions.assertEquals("Такой ленты нет в списке. Пришлите название ещё раз или /cancel",
                                textAnswer(USER_ID, "Нет такой"));
                Assertions.assertEquals("Введите новое название.", textAnswer(USER_ID, FEED_NAME));
                Assertions.assertEquals(
                                "Название не может быть пустым. Пришлите другое название или /cancel",
                                textAnswer(USER_ID, "   "));
                Assertions.assertEquals(
                                "Лента с таким названием уже есть. Пришлите другое название или /cancel",
                                textAnswer(USER_ID, OTHER_NAME));
                Assertions.assertEquals("Лента переименована в «Хабр».", textAnswer(USER_ID, FEED_NAME));
                botLogic.userAnswer(USER_ID, "/rename");
                Assertions.assertEquals("Переименование отменено", textAnswer(USER_ID, "/cancel"));
        }

        /**
         * Тестирование переименования без подписок и нажатия кнопки из
         * устаревшего диалога.
         */
        @Test
        void testRenameButtonErrors() {
                Assertions.assertEquals(new Answer(
                                "Подписок пока нет. Добавь ленту командой /add <url>"),
                                botLogic.userAnswer(USER_ID, "/rename"));
                storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                botLogic.userAnswer(USER_ID, "/rename");
                Assertions.assertEquals("Эта кнопка больше не действует",
                                botLogic.callbackAnswer(OTHER_USER_ID, "rename-feed:0").text());
                textAnswer(USER_ID, "/cancel");
                Assertions.assertEquals("Эта кнопка больше не действует",
                                botLogic.callbackAnswer(USER_ID, "rename-feed:0").text());
                botLogic.userAnswer(USER_ID, "/rename");
                Assertions.assertEquals("Эта кнопка больше не действует",
                                botLogic.callbackAnswer(USER_ID, "rename-feed:5").text());
                Assertions.assertEquals("Эта кнопка больше не действует",
                                botLogic.callbackAnswer(USER_ID, "rename-feed:abc").text());
        }

        /**
         * Тестирование пошаговой установки размера страницы: бот спрашивает
         * число и сохраняет присланное значение.
         */
        @Test
        void testPageSizeDialog() {
                Assertions.assertEquals("Сколько новостей показывать за раз? Пришлите число от 1 до 20",
                                textAnswer(USER_ID, "/pagesize"));
                Assertions.assertEquals("Размер страницы изменён: 2",
                                textAnswer(USER_ID, "2"));
                Answer answer = botLogic.userAnswer(USER_ID, "/latest " + FEED_URL);
                Assertions.assertEquals("""
                                1. Первая — https://example.com/1
                                2. Вторая — https://example.com/2""", answer.text());
        }

        /**
         * Тестирование ошибки в диалоге размера страницы: при неверном числе
         * бот остаётся на том же шаге, а /cancel отменяет действие.
         */
        @Test
        void testPageSizeDialogErrorAndCancel() {
                String error = "Размер страницы должен быть числом от 1 до 20. Пришлите число ещё раз или /cancel";
                botLogic.userAnswer(USER_ID, "/pagesize");
                Assertions.assertEquals(error, textAnswer(USER_ID, "abc"));
                Assertions.assertEquals(error, textAnswer(USER_ID, "21"));
                Assertions.assertEquals("Действие отменено", textAnswer(USER_ID, "/cancel"));
                Assertions.assertEquals("Неизвестная команда. Список команд: /help",
                                textAnswer(USER_ID, "2"));
        }

        /**
         * Проверки команды /search, диалога поиска и перелистывания результатов.
         */
        @Nested
        class SearchTests {
                /**
                 * Подключает тестовые новости к отдельному экземпляру бота для каждого сценария.
                 */
                @BeforeEach
                void setUpSearch() {
                        botLogic = new BotLogic(storage, url -> {
                                if (url.equals(BROKEN_URL)) {
                                        throw new IOException("Лента недоступна");
                                }
                                return SEARCH_NEWS;
                        });
                }

                /**
                 * Тестирование быстрого поиска по всем подпискам: слова через пробел
                 * ищутся по заголовкам и описаниям без учёта регистра.
                 */
                @Test
                void testSearchAllByCommand() {
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        Assertions.assertEquals("""
                                        1. «Хабр» Вышла Java 25 — https://example.com/java
                                        2. «Хабр» Kotlin обновился — https://example.com/kotlin""",
                                        textAnswer(USER_ID, "/search all java kotlin"));
                        Assertions.assertEquals(
                                        "1. «Хабр» Вышла Java 25 — https://example.com/java",
                                        textAnswer(USER_ID, "/search all ПРОГРАММИРОВАНИЯ"));
                }

                /**
                 * Тестирование быстрого поиска по одной ленте: название из одного
                 * слова — без кавычек, из нескольких — в кавычках.
                 */
                @Test
                void testSearchByFeedName() {
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        storage.add(USER_ID, new Feed(OTHER_NAME, OTHER_URL));
                        Assertions.assertEquals(
                                        "1. «Хабр» Вышла Java 25 — https://example.com/java",
                                        textAnswer(USER_ID, "/search хабр java"));
                        Assertions.assertEquals(
                                        "1. «Хабр 2» Вышла Java 25 — https://example.com/java",
                                        textAnswer(USER_ID, "/search \"Хабр 2\" java"));
                }

                /**
                 * Тестирование пошагового поиска: бот показывает кнопки выбора
                 * области поиска, текстовый ввод названия или all тоже работает.
                 */
                @Test
                void testSearchDialog() {
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        Answer answer = botLogic.userAnswer(USER_ID, "/search");
                        Assertions.assertEquals("Где искать?", answer.text());
                        Assertions.assertEquals(List.of(
                                        new Button("Все ленты", "search-feed:all"),
                                        new Button(FEED_NAME, "search-feed:0")), answer.buttons());
                        Assertions.assertEquals("Какие слова искать?", textAnswer(USER_ID, "all"));
                        Assertions.assertEquals(
                                        "1. «Хабр» Сборка Gradle вышла — https://example.com/gradle",
                                        textAnswer(USER_ID, "gradle"));
                }

                /**
                 * Тестирование выбора области поиска кнопками: бот спрашивает
                 * ключевые слова для выбранной ленты или для всех лент.
                 */
                @Test
                void testSearchFeedButtons() {
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        storage.add(USER_ID, new Feed("", OTHER_URL));
                        Answer answer = botLogic.userAnswer(USER_ID, "/search");
                        Assertions.assertEquals(List.of(
                                        new Button("Все ленты", "search-feed:all"),
                                        new Button(FEED_NAME, "search-feed:0"),
                                        new Button(OTHER_URL, "search-feed:1")), answer.buttons());
                        Assertions.assertEquals("Что ищем в ленте «Хабр»?",
                                        botLogic.callbackAnswer(USER_ID, "search-feed:0").text());
                        Assertions.assertEquals(
                                        "1. «Хабр» Вышла Java 25 — https://example.com/java",
                                        textAnswer(USER_ID, "java"));
                        botLogic.userAnswer(USER_ID, "/search");
                        Assertions.assertEquals("Что ищем в ленте «" + OTHER_URL + "»?",
                                        botLogic.callbackAnswer(USER_ID, "search-feed:1").text());
                        Assertions.assertEquals(
                                        "1. Вышла Java 25 — https://example.com/java",
                                        textAnswer(USER_ID, "java"));
                        botLogic.userAnswer(USER_ID, "/search");
                        Assertions.assertEquals("Что ищем во всех лентах?",
                                        botLogic.callbackAnswer(USER_ID, "search-feed:all").text());
                        Assertions.assertEquals("""
                                        1. «Хабр» Сборка Gradle вышла — https://example.com/gradle
                                        2. Сборка Gradle вышла — https://example.com/gradle""",
                                        textAnswer(USER_ID, "gradle"));
                }

                /**
                 * Тестирование выбора области поиска без подписок и нажатия
                 * кнопки из устаревшего диалога.
                 */
                @Test
                void testSearchFeedButtonsErrors() {
                        Assertions.assertEquals(new Answer(
                                        "Подписок пока нет. Добавь ленту командой /add <url>"),
                                        botLogic.userAnswer(USER_ID, "/search"));
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        botLogic.userAnswer(USER_ID, "/search");
                        Assertions.assertEquals("Эта кнопка больше не действует",
                                        botLogic.callbackAnswer(OTHER_USER_ID, "search-feed:0").text());
                        textAnswer(USER_ID, "/cancel");
                        Assertions.assertEquals("Эта кнопка больше не действует",
                                        botLogic.callbackAnswer(USER_ID, "search-feed:0").text());
                        botLogic.userAnswer(USER_ID, "/search");
                        Assertions.assertEquals("Эта кнопка больше не действует",
                                        botLogic.callbackAnswer(USER_ID, "search-feed:5").text());
                        Assertions.assertEquals("Эта кнопка больше не действует",
                                        botLogic.callbackAnswer(USER_ID, "search-feed:abc").text());
                }

                /**
                 * Тестирование ошибок диалога поиска: при неизвестной ленте и пустом
                 * запросе бот остаётся на том же шаге и подсказывает, что ввести.
                 */
                @Test
                void testSearchDialogErrors() {
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        botLogic.userAnswer(USER_ID, "/search");
                        Assertions.assertEquals(
                                        "Такой ленты нет в списке. Пришлите название ещё раз или /cancel",
                                        textAnswer(USER_ID, OTHER_NAME));
                        Assertions.assertEquals("Какие слова искать?", textAnswer(USER_ID, FEED_NAME));
                        Assertions.assertEquals("Укажите ключевые слова для поиска",
                                        textAnswer(USER_ID, "   "));
                        Assertions.assertEquals(
                                        "1. «Хабр» Новости футбола — https://example.com/football",
                                        textAnswer(USER_ID, "новости"));
                }

                /**
                 * Тестирование отмены поиска на разных шагах диалога: ключевые слова
                 * не сохраняются, после отмены обычный текст — неизвестная команда.
                 */
                @Test
                void testSearchCancel() {
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        botLogic.userAnswer(USER_ID, "/search");
                        Assertions.assertEquals("Поиск отменен", textAnswer(USER_ID, "/cancel"));
                        botLogic.userAnswer(USER_ID, "/search");
                        botLogic.userAnswer(USER_ID, "all");
                        Assertions.assertEquals("Поиск отменен", textAnswer(USER_ID, "/cancel"));
                        Assertions.assertEquals("Неизвестная команда. Список команд: /help",
                                        textAnswer(USER_ID, "java"));
                }

                /**
                 * Тестирование того, что диалоги поиска у разных пользователей
                 * независимы: каждый находится на своём шаге.
                 */
                @Test
                void testSearchDialogsArePerUser() {
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        storage.add(OTHER_USER_ID, new Feed(OTHER_NAME, OTHER_URL));
                        botLogic.userAnswer(USER_ID, "/search");
                        botLogic.userAnswer(OTHER_USER_ID, "/search");
                        Assertions.assertEquals("Какие слова искать?", textAnswer(USER_ID, "all"));
                        Assertions.assertEquals("Какие слова искать?", textAnswer(OTHER_USER_ID, OTHER_NAME));
                        Assertions.assertEquals(
                                        "1. «Хабр» Kotlin обновился — https://example.com/kotlin",
                                        textAnswer(USER_ID, "kotlin"));
                        Assertions.assertEquals(
                                        "1. «Хабр 2» Сборка Gradle вышла — https://example.com/gradle",
                                        textAnswer(OTHER_USER_ID, "gradle"));
                }

                /**
                 * Проверяет перелистывание результатов, сквозную нумерацию и
                 * отсутствие кнопки на последней странице.
                 */
                @Test
                void testSearchPages() {
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        botLogic.userAnswer(USER_ID, "/pagesize 1");
                        Answer first = botLogic.userAnswer(USER_ID, "/search all вышла kotlin");
                        Assertions.assertEquals(
                                        "1. «Хабр» Вышла Java 25 — https://example.com/java",
                                        first.text());
                        Assertions.assertEquals(1, first.buttons().size());
                        Button firstButton = first.buttons().getFirst();
                        Assertions.assertEquals("Показать ещё", firstButton.text());
                        Answer second = botLogic.callbackAnswer(USER_ID, firstButton.data());
                        Assertions.assertEquals(
                                        "2. «Хабр» Kotlin обновился — https://example.com/kotlin",
                                        second.text());
                        Assertions.assertEquals(1, second.buttons().size());
                        Assertions.assertEquals("Эта кнопка больше не действует",
                                        botLogic.callbackAnswer(USER_ID, firstButton.data()).text());
                        Answer last = botLogic.callbackAnswer(USER_ID, second.buttons().getFirst().data());
                        Assertions.assertEquals(
                                        "3. «Хабр» Сборка Gradle вышла — https://example.com/gradle",
                                        last.text());
                        Assertions.assertTrue(last.buttons().isEmpty());
                        Assertions.assertEquals("Эта кнопка больше не действует",
                                        botLogic.callbackAnswer(USER_ID, second.buttons().getFirst().data()).text());
                }

                /**
                 * Проверяет, что новый поиск заменяет предыдущий только у своего пользователя.
                 */
                @Test
                void testSearchButtonsArePerUser() {
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        storage.add(OTHER_USER_ID, new Feed(OTHER_NAME, OTHER_URL));
                        botLogic.userAnswer(USER_ID, "/pagesize 1");
                        botLogic.userAnswer(OTHER_USER_ID, "/pagesize 1");
                        String first = botLogic.userAnswer(USER_ID, "/search all вышла")
                                        .buttons().getFirst().data();
                        String other = botLogic.userAnswer(OTHER_USER_ID, "/search all вышла")
                                        .buttons().getFirst().data();

                        Assertions.assertEquals("Эта кнопка больше не действует",
                                        botLogic.callbackAnswer(OTHER_USER_ID, first).text());
                        botLogic.userAnswer(USER_ID, "/search all kotlin");
                        Assertions.assertEquals("Эта кнопка больше не действует",
                                        botLogic.callbackAnswer(USER_ID, first).text());
                        Assertions.assertEquals(
                                        "2. «Хабр 2» Сборка Gradle вышла — https://example.com/gradle",
                                        botLogic.callbackAnswer(OTHER_USER_ID, other).text());
                }

                /**
                 * Тестирование ошибок быстрого поиска: отсутствие подписок, неизвестная
                 * лента, пустой запрос и отсутствие совпадений.
                 */
                @Test
                void testSearchErrors() {
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        Assertions.assertEquals(
                                        "Подписок пока нет. Добавь ленту командой /add <url>",
                                        textAnswer(OTHER_USER_ID, "/search all java"));
                        Assertions.assertEquals("Такой ленты нет в списке",
                                        textAnswer(USER_ID, "/search НетТакойЛенты java"));
                        Assertions.assertEquals("Укажите ключевые слова для поиска",
                                        textAnswer(USER_ID, "/search all"));
                        Assertions.assertEquals("Укажите ключевые слова для поиска",
                                        textAnswer(USER_ID, "/search " + FEED_NAME));
                        Assertions.assertEquals("Ничего не найдено",
                                        textAnswer(USER_ID, "/search all теннис"));
                }

                /**
                 * Тестирование ошибки чтения ленты во время поиска.
                 */
                @Test
                void testSearchFeedReadError() {
                        storage.add(USER_ID, new Feed(FEED_NAME, BROKEN_URL));
                        Assertions.assertEquals("Не удалось прочитать ленту",
                                        textAnswer(USER_ID, "/search all Первая"));
                }

                /**
                 * Проверяет, что ровно одна полная страница не получает кнопку и что
                 * лента, добавленная по ссылке, показывается без пустого названия.
                 */
                @Test
                void testSearchExactPageFromUnnamedFeed() {
                        storage.add(USER_ID, new Feed("", FEED_URL));
                        botLogic.userAnswer(USER_ID, "/pagesize 2");

                        Answer answer = botLogic.userAnswer(USER_ID, "/search ALL java kotlin");

                        Assertions.assertEquals(new Answer("""
                                        1. Вышла Java 25 — https://example.com/java
                                        2. Kotlin обновился — https://example.com/kotlin"""), answer);
                }

                /**
                 * Проверяет, что неполная последняя страница поиска не читает RSS
                 * повторно и что диалог завершается после ввода слов.
                 */
                @Test
                void testSearchDialogShowsRemainingResultsWithoutReadingAgain() {
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        List<String> reads = new ArrayList<>();
                        botLogic = new BotLogic(storage, url -> {
                                reads.add(url);
                                return List.of(
                                                new FeedItem("Java: первая", "https://example.com/1", ""),
                                                new FeedItem("Java: вторая", "https://example.com/2", ""),
                                                new FeedItem("Java: третья", "https://example.com/3", ""));
                        });
                        botLogic.userAnswer(USER_ID, "/pagesize 2");
                        botLogic.userAnswer(USER_ID, "/search");
                        botLogic.userAnswer(USER_ID, "ALL");

                        Answer first = botLogic.userAnswer(USER_ID, "java");
                        Assertions.assertEquals("""
                                        1. «Хабр» Java: первая — https://example.com/1
                                        2. «Хабр» Java: вторая — https://example.com/2""", first.text());
                        Assertions.assertEquals("Неизвестная команда. Список команд: /help",
                                        textAnswer(USER_ID, "java"));
                        Assertions.assertEquals(new Answer("3. «Хабр» Java: третья — https://example.com/3"),
                                        botLogic.callbackAnswer(USER_ID, first.buttons().getFirst().data()));
                        Assertions.assertEquals(List.of(FEED_URL), reads);
                }

                /**
                 * Проверяет, что переключение страниц /latest и /search использует
                 * разные позиции, а обычная выдача включает все новости.
                 */
                @Test
                void testSearchAndLatestHaveIndependentPages() {
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        botLogic.userAnswer(USER_ID, "/pagesize 1");
                        Answer latest = botLogic.userAnswer(USER_ID, "/latest Хабр");
                        Answer search = botLogic.userAnswer(USER_ID, "/search all вышла");

                        Assertions.assertEquals("2. Kotlin обновился — https://example.com/kotlin",
                                        botLogic.callbackAnswer(USER_ID, latest.buttons().getFirst().data()).text());
                        Assertions.assertEquals(new Answer("2. «Хабр» Сборка Gradle вышла — https://example.com/gradle"),
                                        botLogic.callbackAnswer(USER_ID, search.buttons().getFirst().data()));
                }

                /** Проверяет сообщение при незакрытой кавычке и отсутствие чтения ленты. */
                @Test
                void testSearchRejectsUnclosedQuote() {
                        botLogic = new BotLogic(storage, url -> Assertions.fail("Ленту читать не нужно"));

                        Assertions.assertEquals(new Answer(
                                        "Название в кавычках должно заканчиваться закрывающей кавычкой"),
                                        botLogic.userAnswer(USER_ID, "/search \"Хабр 2 java"));
                }

                /** Проверяет, что поиск по всем подпискам читает все свои ленты и только их. */
                @Test
                void testSearchAllUsesOnlyOwnSubscriptions() {
                        storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                        storage.add(USER_ID, new Feed(OTHER_NAME, OTHER_URL));
                        storage.add(OTHER_USER_ID, new Feed("Чужая лента", BROKEN_URL));
                        botLogic = new BotLogic(storage, url -> {
                                if (url.equals(BROKEN_URL)) {
                                        return Assertions.fail("Чужую ленту читать не нужно");
                                }
                                return List.of(new FeedItem("Java", url, ""));
                        });

                        Assertions.assertEquals(new Answer("""
                                        1. «Хабр» Java — https://habr.com/rss
                                        2. «Хабр 2» Java — https://example.com/rss"""),
                                        botLogic.userAnswer(USER_ID, "/search all java"));
                        Assertions.assertEquals(new Answer("Такой ленты нет в списке"),
                                        botLogic.userAnswer(USER_ID, "/search \"Чужая лента\" java"));
                }
        }

        /**
         * Тестирование команды /stats: по умолчанию статистика за 7 дней по
         * всем подпискам, включая ленту без новостей за период.
         */
        @Test
        void testStatsDefaultPeriod() {
                storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                storage.add(USER_ID, new Feed(OTHER_NAME, OTHER_URL));
                botLogic = new BotLogic(storage, url -> {
                        if (url.equals(FEED_URL)) {
                                return List.of(datedNews("Вышла новая версия Java", 1),
                                                datedNews("Релиз Java", 3));
                        }
                        return List.of(datedNews("Старая новость", 20));
                }, Clock.fixed(Instant.parse("2024-06-08T12:00:00Z"), ZoneOffset.UTC));

                Assertions.assertEquals("Статистика за 7 дней:\n"
                                + "Хабр — 2 новости. Самые частые слова: java, версия, вышла, новая, релиз\n"
                                + "Хабр 2 — новостей за этот период нет",
                                textAnswer(USER_ID, "/stats"));
        }

        /**
         * Тестирование команды /stats с параметром: статистика за указанное
         * число дней.
         */
        @Test
        void testStatsWithPeriodParameter() {
                storage.add(USER_ID, new Feed(FEED_NAME, FEED_URL));
                botLogic = new BotLogic(storage, url -> List.of(
                                datedNews("Новость Java", 20)),
                                Clock.fixed(Instant.parse("2024-06-08T12:00:00Z"), ZoneOffset.UTC));

                Assertions.assertEquals("Статистика за 7 дней:\n"
                                + "Хабр — новостей за этот период нет",
                                textAnswer(USER_ID, "/stats"));
                Assertions.assertEquals("Статистика за 30 дней:\n"
                                + "Хабр — 1 новость. Самые частые слова: java, новость",
                                textAnswer(USER_ID, "/stats 30"));
        }

        /**
         * Тестирование ошибок команды /stats: неверный период и отсутствие
         * подписок.
         */
        @Test
        void testStatsErrors() {
                String error = "Укажите период от 1 до 30 дней";
                Assertions.assertEquals(error, textAnswer(USER_ID, "/stats 0"));
                Assertions.assertEquals(error, textAnswer(USER_ID, "/stats 31"));
                Assertions.assertEquals(error, textAnswer(USER_ID, "/stats abc"));
                Assertions.assertEquals("Подписок пока нет. Добавь ленту командой /add <url>",
                                textAnswer(USER_ID, "/stats"));
        }

        /**
         * Возвращает новость с датой публикации daysAgo дней назад от
         * 2024-06-08T12:00:00Z.
         */
        private static FeedItem datedNews(String title, int daysAgo) {
                String pubDate = java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME
                                .format(Instant.parse("2024-06-08T12:00:00Z")
                                                .minusSeconds(daysAgo * 24L * 3600)
                                                .atOffset(ZoneOffset.UTC));
                return new FeedItem(title, "https://example.com/1", pubDate);
        }
}
