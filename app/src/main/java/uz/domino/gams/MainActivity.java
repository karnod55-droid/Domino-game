package uz.domino.gams;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.tts.Voice;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity implements ReaderLayout.Listener {
    private static final int MENU = 0, GAME = 1, SIDE = 2, SETTINGS = 3, HELP = 4;
    private static final int UZ = 0, RU = 1, EN = 2;
    private static final Locale[] LOCALES = {new Locale("uz", "UZ"), new Locale("ru", "RU"), Locale.US};
    private static final float[] RATES = {0.8f, 1f, 1.3f, 1.6f, 2f};
    private static final int[] TARGETS = {50, 101, 151};

    private SharedPreferences prefs;
    private Speaker speaker;
    private SoundPool sounds;
    private int tileSound;
    private ReaderLayout root;
    private LinearLayout list;
    private Engine game;
    private int screen = MENU;
    private int sideTile = -1;
    private int lang;
    private String message = "";
    private final List<CharSequence> labels = new ArrayList<>();
    private final List<Runnable> actions = new ArrayList<>();
    private final List<CardButton.Picture> pictures = new ArrayList<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        lang = Math.max(UZ, Math.min(EN, prefs.getInt("lang", UZ)));
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        speaker = new Speaker(this);
        configureSpeaker();
        sounds = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()).build();
        tileSound = sounds.load(this, R.raw.tile, 1);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(24, 24, 24, 24);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        root = new ReaderLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(24, 110, 66), Color.rgb(5, 40, 25)}));
        root.setFitsSystemWindows(true);
        root.addView(scroll);
        root.list = list;
        root.listener = this;
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        AccessibilityManager am = (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        boolean systemReader = am != null && am.isTouchExplorationEnabled();
        root.active = !systemReader && prefs.getBoolean("reader", true);
        show(screen, message.isEmpty() ? t(
                "Domino. Keyingi bo'lim: o'ngga suring. Tanlash: ikki marta bosing.",
                "Домино. Следующий пункт: проведите вправо. Выбор: двойное касание.",
                "Domino. Swipe right for the next item. Double tap to select.") : message, true);
    }

    @Override
    protected void onPause() {
        speaker.stop();
        root.removeCallbacks(clack);
        sounds.autoPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        speaker.shutdown();
        sounds.release();
        super.onDestroy();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (screen == MENU) super.onBackPressed();
        else if (screen == SIDE) show(GAME, t("Bekor qilindi.", "Отменено.", "Cancelled."), true);
        else show(MENU, t("Menyu.", "Меню.", "Menu."), true);
    }

    // ---------- speech ----------

    private String t(String uz, String ru, String en) {
        return lang == UZ ? uz : lang == RU ? ru : en;
    }

    private void configureSpeaker() {
        speaker.configure(LOCALES[lang], prefs.getString("voice" + lang, ""), RATES[prefs.getInt("rate", 1)]);
    }

    private boolean systemReaderOn() {
        AccessibilityManager am = (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        return am != null && am.isTouchExplorationEnabled();
    }

    /** Says a game message through TalkBack or Jieshuo if one is on, otherwise with our own voice. */
    @SuppressWarnings("deprecation")
    private void announce(String text) {
        if (systemReaderOn()) root.postDelayed(() -> root.announceForAccessibility(text), 500);
        else speaker.say(text);
    }

    @Override
    public void onFocus(View item) {
        speaker.say(((Button) item).getText().toString());
    }

    @Override
    public void onSwipeUp() {
        announce(game != null && (screen == GAME || screen == SIDE) ? tableText() : message);
    }

    @Override
    public void onSwipeDown() {
        announce(game != null && (screen == GAME || screen == SIDE) ? handText() : message);
    }

    // ---------- screens ----------

    private void item(CharSequence label, Runnable action) {
        labels.add(label);
        actions.add(action);
        pictures.add(null);
    }

    /** Gives the item added last a picture. */
    private CardButton.Picture picture() {
        CardButton.Picture p = new CardButton.Picture();
        pictures.set(pictures.size() - 1, p);
        return p;
    }

    private void show(int next, String say, boolean newScreen) {
        screen = next;
        message = say;
        labels.clear();
        actions.clear();
        pictures.clear();
        if (screen == MENU) buildMenu();
        else if (screen == GAME) buildGame();
        else if (screen == SIDE) buildSide();
        else if (screen == SETTINGS) buildSettings();
        else buildHelp();
        render(newScreen);
        announce(say);
    }

    /** Reuses the buttons so that the screen reader keeps its place. */
    private void render(boolean newScreen) {
        while (list.getChildCount() > labels.size()) list.removeViewAt(list.getChildCount() - 1);
        for (int i = 0; i < labels.size(); i++) {
            CardButton b = (CardButton) list.getChildAt(i);
            if (b == null) {
                b = new CardButton(this);
                list.addView(b, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            b.setPicture(pictures.get(i));
            b.setText(labels.get(i));
            final Runnable action = actions.get(i);
            b.setOnClickListener(v -> action.run());
        }
        root.refresh(newScreen);
        if (newScreen && list.getParent() instanceof ScrollView) ((ScrollView) list.getParent()).scrollTo(0, 0);
    }

    private void buildMenu() {
        if (game != null) item(t("O'yinni davom ettirish", "Продолжить игру", "Continue game"),
                () -> show(GAME, tableText(), true));
        item(t("Yangi o'yin, bozorli", "Новая игра с базаром", "New game, draw"), () -> start(true));
        CardButton.Picture logo = picture();
        logo.tile = new Engine.Tile(6, 6);
        logo.playable = true;
        item(t("Yangi o'yin, bozorsiz", "Новая игра без базара", "New game, block"), () -> start(false));
        item(t("Sozlamalar", "Настройки", "Settings"), () -> show(SETTINGS, t("Sozlamalar.", "Настройки.", "Settings."), true));
        item(t("Yordam", "Помощь", "Help"), () -> show(HELP, t("Yordam.", "Помощь.", "Help."), true));
        item(t("Chiqish", "Выход", "Exit"), this::finish);
        String developer = t("Dasturchi: Karnod", "Разработчик: Karnod", "Developer: Karnod");
        item(developer, () -> announce(developer));
    }

    private void buildGame() {
        item(message, () -> announce(message));
        item(tableText(), () -> announce(chainText()));
        picture().chain = new ArrayList<>(game.chain);
        item(infoText(), () -> announce(infoText()));
        picture().backs = game.hands.get(1).size();
        if (game.over) {
            boolean matchOver = matchWinner() >= 0;
            item(matchOver ? t("Yangi o'yin", "Новая игра", "New game")
                    : t("Keyingi raund", "Следующий раунд", "Next round"), () -> {
                if (matchOver) {
                    start(game.drawMode);
                } else {
                    game.newRound();
                    show(GAME, computerTurns(new StringBuilder(t("Yangi raund. ", "Новый раунд. ", "New round. "))), true);
                }
            });
        } else {
            List<Engine.Tile> hand = game.hands.get(0);
            for (int i = 0; i < hand.size(); i++) {
                final int index = i;
                Engine.Tile tile = hand.get(i);
                String label = tileName(tile);
                if (game.playable(tile)) label += t(", mos", ", подходит", ", playable");
                item(label, () -> choose(index));
                CardButton.Picture p = picture();
                p.tile = tile;
                p.playable = game.playable(tile);
            }
            if (game.canDraw(0)) item(t("Bozordan olish", "Взять из базара", "Draw a tile"), this::draw);
            else if (!game.canPlay(0)) item(t("O'tkazib yuborish", "Пропустить ход", "Pass"), this::pass);
        }
        item(t("Menyu", "Меню", "Menu"), () -> show(MENU, t("Menyu.", "Меню.", "Menu."), true));
    }

    private void buildSide() {
        Engine.Tile tile = game.hands.get(0).get(sideTile);
        item(t("Chap tomonga, ", "Налево, к числу ", "Left end, ") + number(game.end(Engine.LEFT)),
                () -> place(sideTile, Engine.LEFT));
        item(t("O'ng tomonga, ", "Направо, к числу ", "Right end, ") + number(game.end(Engine.RIGHT)),
                () -> place(sideTile, Engine.RIGHT));
        item(t("Bekor qilish: ", "Отмена: ", "Cancel: ") + tileName(tile),
                () -> show(GAME, t("Bekor qilindi.", "Отменено.", "Cancelled."), true));
    }

    private void buildSettings() {
        String[] names = {"O'zbek tili", "Русский язык", "English"};
        item(t("Til: ", "Язык: ", "Language: ") + names[lang], () -> {
            lang = (lang + 1) % 3;
            prefs.edit().putInt("lang", lang).apply();
            configureSpeaker();
            show(SETTINGS, names[lang], false);
        });
        List<Voice> voices = speaker.voices();
        String current = prefs.getString("voice" + lang, "");
        int at = -1;
        for (int i = 0; i < voices.size(); i++) if (voices.get(i).getName().equals(current)) at = i;
        final int index = at;
        item(t("Ovoz: ", "Голос: ", "Voice: ") + (at < 0 ? t("standart", "по умолчанию", "default") : (at + 1) + ", " + current), () -> {
            List<Voice> now = speaker.voices();
            if (now.isEmpty()) {
                announce(t("Bu til uchun ovoz topilmadi. Telefon nutq sozlamalarini oching.",
                        "Для этого языка нет голосов. Откройте настройки речи телефона.",
                        "No voices for this language. Open the phone speech settings."));
                return;
            }
            String name = now.get((index + 1) % now.size()).getName();
            prefs.edit().putString("voice" + lang, name).apply();
            configureSpeaker();
            show(SETTINGS, t("Ovoz tanlandi. Bir, ikki, uch.", "Голос выбран. Один, два, три.", "Voice selected. One, two, three."), false);
        });
        item(t("Nutq tezligi: ", "Скорость речи: ", "Speech rate: ") + RATES[prefs.getInt("rate", 1)], () -> {
            prefs.edit().putInt("rate", (prefs.getInt("rate", 1) + 1) % RATES.length).apply();
            configureSpeaker();
            show(SETTINGS, t("Tezlik: ", "Скорость: ", "Rate: ") + RATES[prefs.getInt("rate", 1)], false);
        });
        boolean reader = prefs.getBoolean("reader", true);
        item(t("O'rnatilgan skrinrider: ", "Встроенный скринридер: ", "Built-in screen reader: ") + onOff(reader), () -> {
            boolean value = !prefs.getBoolean("reader", true);
            prefs.edit().putBoolean("reader", value).apply();
            root.active = value && !systemReaderOn();
            show(SETTINGS, t("Skrinrider: ", "Скринридер: ", "Screen reader: ") + onOff(value), false);
        });
        boolean smart = prefs.getBoolean("smart", true);
        item(t("Raqib: ", "Соперник: ", "Opponent: ") + (smart ? t("kuchli", "сильный", "strong") : t("oson", "лёгкий", "easy")), () -> {
            prefs.edit().putBoolean("smart", !prefs.getBoolean("smart", true)).apply();
            show(SETTINGS, t("Yangi o'yindan boshlab.", "Подействует с новой игры.", "Applies to a new game."), false);
        });
        item(t("G'alaba ochkosi: ", "Играть до очков: ", "Target score: ") + target(), () -> {
            prefs.edit().putInt("target", (prefs.getInt("target", 1) + 1) % TARGETS.length).apply();
            show(SETTINGS, String.valueOf(target()), false);
        });
        boolean sound = prefs.getBoolean("sound", true);
        item(t("Tosh ovozi: ", "Звук костей: ", "Tile sound: ") + onOff(sound), () -> {
            boolean value = !prefs.getBoolean("sound", true);
            prefs.edit().putBoolean("sound", value).apply();
            if (value) tileSound(0);
            show(SETTINGS, t("Tosh ovozi: ", "Звук костей: ", "Tile sound: ") + onOff(value), false);
        });
        item(t("Telefonning nutq sozlamalari", "Настройки речи телефона", "Phone speech settings"), () -> {
            try {
                startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
            } catch (RuntimeException e) {
                announce(t("Ochib bo'lmadi.", "Не удалось открыть.", "Could not open."));
            }
        });
        item(t("Orqaga", "Назад", "Back"), () -> show(MENU, t("Menyu.", "Меню.", "Menu."), true));
    }

    private void buildHelp() {
        String[] lines = {
                t("O'ngga yoki chapga suring: keyingi yoki oldingi bo'lim.",
                        "Проведите вправо или влево: следующий или предыдущий пункт.",
                        "Swipe right or left: next or previous item."),
                t("Ikki marta bosing: tanlash.", "Двойное касание: выбрать.", "Double tap: select."),
                t("Bosing yoki barmoqni sekin yuriting: ostidagi bo'lim o'qiladi.",
                        "Коснитесь или медленно ведите пальцем: читается то, что под ним.",
                        "Touch or slide slowly: reads what is under your finger."),
                t("Yuqoriga suring: stol holati. Pastga suring: qo'lingizdagi toshlar.",
                        "Проведите вверх: стол. Вниз: ваши кости.",
                        "Swipe up: the table. Swipe down: your tiles."),
                t("TalkBack yoki Jieshuo yoqilgan bo'lsa, ularning odatdagi imo-ishoralari ishlaydi.",
                        "Если включён TalkBack или Jieshuo, действуют их обычные жесты.",
                        "With TalkBack or Jieshuo on, use their usual gestures."),
                t("Zanjir uchiga mos tosh qo'ying. Birinchi bo'lib toshlarini tugatgan yutadi va raqibdagi ochkolarni oladi.",
                        "Кладите кость, подходящую к концу цепи. Кто первым избавится от костей, получает очки соперника.",
                        "Play a tile matching an end of the chain. The first to empty their hand scores the opponent's pips."),
                t("Ikkalangiz ham yura olmasangiz, ochkosi kam o'yinchi farqni oladi.",
                        "Если никто не может ходить, игрок с меньшей суммой получает разницу.",
                        "If nobody can move, the lower hand scores the difference.")};
        for (String line : lines) item(line, () -> announce(line));
        item(t("Orqaga", "Назад", "Back"), () -> show(MENU, t("Menyu.", "Меню.", "Menu."), true));
    }

    // ---------- sounds ----------

    private final Runnable clack = () -> sounds.play(tileSound, 1f, 1f, 1, 0, 1f);

    /** One knock for a tile, after the given delay. */
    private void tileSound(long delay) {
        if (prefs.getBoolean("sound", true)) root.postDelayed(clack, delay);
    }

    // ---------- game ----------

    private void start(boolean drawMode) {
        game = new Engine(drawMode, prefs.getBoolean("smart", true), new Random());
        show(GAME, computerTurns(new StringBuilder(t("O'yin boshlandi. ", "Игра началась. ", "Game started. "))), true);
    }

    private void choose(int index) {
        Engine.Tile tile = game.hands.get(0).get(index);
        boolean left = game.fits(tile, Engine.LEFT), right = game.fits(tile, Engine.RIGHT);
        if (!left && !right) {
            vibrate(150);
            announce(t("Bu tosh mos emas.", "Эта кость не подходит.", "This tile does not fit."));
        } else if (left && right && !game.chain.isEmpty() && game.end(Engine.LEFT) != game.end(Engine.RIGHT)) {
            sideTile = index;
            show(SIDE, t("Qaysi tomonga?", "С какой стороны?", "Which end?"), true);
        } else {
            place(index, left ? Engine.LEFT : Engine.RIGHT);
        }
    }

    private void place(int index, int side) {
        String name = tileName(game.hands.get(0).get(index));
        if (!game.play(index, side)) return;
        tileSound(0);
        show(GAME, computerTurns(new StringBuilder(t("Siz qo'ydingiz: ", "Вы положили ", "You played ") + name + ". ")), true);
    }

    private void draw() {
        Engine.Tile tile = game.draw();
        if (tile == null) return;
        String text = t("Oldingiz: ", "Вы взяли ", "You drew ") + tileName(tile) + ". "
                + (game.playable(tile) ? t("Mos keladi.", "Подходит.", "It fits.") : t("Mos emas.", "Не подходит.", "It does not fit."));
        show(GAME, text, false);
    }

    private void pass() {
        if (!game.pass()) return;
        show(GAME, computerTurns(new StringBuilder(t("Siz o'tkazdingiz. ", "Вы пропустили ход. ", "You passed. "))), true);
    }

    /** Lets the computer move until it is the human's turn, and describes what happened. */
    private String computerTurns(StringBuilder text) {
        int drawn = 0;
        int placed = 0;
        while (!game.over && game.turn == 1) {
            int[] move = game.choose();
            if (move != null) {
                Engine.Tile tile = game.hands.get(1).get(move[0]);
                if (drawn > 0) text.append(drawnText(drawn));
                drawn = 0;
                game.play(move[0], move[1]);
                tileSound(400L * ++placed);
                text.append(t("Raqib qo'ydi: ", "Соперник положил ", "Opponent played ")).append(tileName(tile)).append(". ");
            } else if (game.canDraw(1)) {
                game.draw();
                drawn++;
            } else {
                if (drawn > 0) text.append(drawnText(drawn));
                drawn = 0;
                game.pass();
                text.append(t("Raqib o'tkazdi. ", "Соперник пропустил ход. ", "Opponent passed. "));
            }
        }
        if (game.over) {
            vibrate(500);
            if (game.winner == 0) text.append(t("Raundda siz yutdingiz. ", "Вы выиграли раунд. ", "You won the round. "));
            else if (game.winner == 1) text.append(t("Raundda raqib yutdi. ", "Раунд выиграл соперник. ", "The opponent won the round. "));
            else text.append(t("Durang. ", "Ничья. ", "Draw. "));
            if (game.winner >= 0) text.append(t("Ochko: ", "Очки: ", "Points: ")).append(game.points).append(". ");
            text.append(scoreText());
            if (matchWinner() == 0) text.append(t(" O'yinda g'alaba sizniki!", " Вы победили в игре!", " You won the match!"));
            if (matchWinner() == 1) text.append(t(" O'yinda raqib g'olib.", " Игру выиграл соперник.", " The opponent won the match."));
        } else {
            vibrate(60);
            text.append(tableText()).append(". ").append(t("Sizning navbatingiz.", "Ваш ход.", "Your turn."));
        }
        return text.toString();
    }

    private String drawnText(int count) {
        return t("Raqib bozordan oldi: ", "Соперник взял из базара: ", "Opponent drew: ") + count + ". ";
    }

    private int target() { return TARGETS[prefs.getInt("target", 1)]; }

    private int matchWinner() {
        if (game.score[0] >= target()) return 0;
        return game.score[1] >= target() ? 1 : -1;
    }

    private String onOff(boolean on) {
        return on ? t("yoqilgan", "включён", "on") : t("o'chirilgan", "выключен", "off");
    }

    private String number(int n) {
        return n == 0 ? t("bo'sh", "пусто", "blank") : String.valueOf(n);
    }

    private String tileName(Engine.Tile tile) {
        if (tile.isDouble()) return t("dubl ", "дубль ", "double ") + number(tile.a);
        return number(tile.a) + t(" va ", " и ", " and ") + number(tile.b);
    }

    private String tableText() {
        if (game.chain.isEmpty()) return t("Stol bo'sh", "Стол пуст", "The table is empty");
        return t("Stol. Chapda ", "Стол. Слева ", "Table. Left ") + number(game.end(Engine.LEFT))
                + t(", o'ngda ", ", справа ", ", right ") + number(game.end(Engine.RIGHT));
    }

    private String chainText() {
        if (game.chain.isEmpty()) return tableText();
        StringBuilder text = new StringBuilder(t("Chapdan o'ngga: ", "Слева направо: ", "From left to right: "));
        for (Engine.Tile tile : game.chain) text.append(number(tile.a)).append(' ').append(number(tile.b)).append(". ");
        return text.toString();
    }

    private String handText() {
        StringBuilder text = new StringBuilder(t("Qo'lingizda: ", "У вас: ", "Your tiles: "));
        for (Engine.Tile tile : game.hands.get(0)) text.append(tileName(tile)).append(". ");
        return text.toString();
    }

    private String scoreText() {
        return t("Hisob: siz ", "Счёт: вы ", "Score: you ") + game.score[0]
                + t(", raqib ", ", соперник ", ", opponent ") + game.score[1] + ".";
    }

    private String infoText() {
        String text = t("Raqibda toshlar: ", "Костей у соперника: ", "Opponent's tiles: ") + game.hands.get(1).size() + ". ";
        if (game.drawMode) text += t("Bozorda: ", "В базаре: ", "In the boneyard: ") + game.stock.size() + ". ";
        return text + scoreText();
    }

    @SuppressWarnings("deprecation")
    private void vibrate(int millis) {
        Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (v != null && v.hasVibrator()) v.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE));
    }
}
