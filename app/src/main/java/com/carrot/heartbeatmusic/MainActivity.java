package com.carrot.heartbeatmusic;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.location.Address;
import android.location.Geocoder;
import android.location.LocationManager;
import android.net.Uri;
import androidx.core.os.CancellationSignal;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.speech.RecognizerIntent;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;
import androidx.core.location.LocationManagerCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.function.Consumer;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int MUSIC_PAGE_SIZE = 12;
    private static final int VOICE_SEARCH_REQUEST = 42;
    private static final int EXPORT_MP3_REQUEST = 43;
    private static final int AUDIO_PERMISSION_REQUEST = 44;
    private static final int ADD_DEVICE_AUDIO_REQUEST = 45;
    private static final int AVATAR_CAMERA = 46;
    private static final int AVATAR_PICKER = 47;
    private static final int PROFILE_LOCATION = 48;
    private ProfileMedia profileMedia;
    private static final String PLAY_PACKAGE = "com.carrotstore.heartbeatmusic";
    private static final String PLAY_URL = "https://play.google.com/store/apps/details?id=" + PLAY_PACKAGE;
    private static final String PREF_LOCAL_PLAYLIST = "local_playlist";
    private static final String PREF_ADDED_DEVICE_SONGS = "added_device_songs";
    private static final String PREF_OFFLINE_DOWNLOAD_PREFIX = "offline_download_";
    private static final int[] SLEEP_TIMER_MINUTES = new int[]{5, 15, 30, 60, 120, 180};
    private static final int LOOP_MODE_OFF = 0;
    private static final int LOOP_MODE_ALL = 1;
    private static final int LOOP_MODE_ONE = 2;
    private static final int LOOP_MODE_SHUFFLE = 3;
    private static final long UI_LABEL_TTL_MS = 24L * 60L * 60L * 1000L;
    private static final int DARK = Color.rgb(16, 11, 9);
    private static final int BG = Color.rgb(255, 247, 242);
    private static final int CARD = Color.WHITE;
    private static final int TEXT = Color.rgb(21, 17, 15);
    private static final int MUTED = Color.rgb(117, 97, 91);
    private static final int ACCENT = Color.rgb(255, 106, 0);

    private MusicRepository repository;
    private MonetizationManager monetizationManager;
    private ImageLoader imageLoader;
    private final PlaylistManager localPlaylist = new PlaylistManager();
    private final Map<String, PlaylistManager> categories = new LinkedHashMap<>();
    private String localCategory = "";
    private CloudPlaylist cloudPlaylist;
    private int playingCloudId;
    private PlaylistManager playlistManager = localPlaylist;
    private final List<Song> currentSongs = new ArrayList<>();
    private final List<Song> homeSongs = new ArrayList<>();
    private final List<Song> deviceSongs = new ArrayList<>();
    private final List<Song> addedDeviceSongs = new ArrayList<>();
    private final List<Song> scannedDeviceSongs = new ArrayList<>();
    private final List<Song> randomSongs = new ArrayList<>();
    private final Map<String, Song> songDetails = new HashMap<>();
    private final Map<String, List<ImageView>> songLoadingViews = new HashMap<>();
    private final List<MusicLanguage> languages = new ArrayList<>();
    private final List<MusicMenuAction> menuActions = new ArrayList<>();
    private final Map<String, ImageView> bottomMenuIcons = new HashMap<>();
    private final Map<String, TextView> bottomMenuLabels = new HashMap<>();
    private final Handler sleepTimerHandler = new Handler(Looper.getMainLooper());
    private final Handler playbackPositionHandler = new Handler(Looper.getMainLooper());
    private LinearLayout songList;
    private ScrollView mainScrollView;
    private ProgressBar progressBar;
    private ProgressBar playbackProgressBar;
    private ProgressBar playbackPositionBar;
    private TextView playbackTimeView;
    private TextView nowPlayingTitleView;
    private TextView nowPlayingArtistView;
    private LinearLayout languageButton;
    private ImageView languageIcon;
    private TextView languageText;
    private EditText searchInput;
    private ImageView searchLoadingIcon;
    private ImageButton searchClearButton;
    private ImageButton searchMicButton;
    private LinearLayout playerBar;
    private LinearLayout bottomMenu;
    private ImageButton prevButton;
    private ImageButton playPauseButton;
    private ImageButton nextButton;
    private ImageButton loopModeButton;
    private ImageButton infoButton;
    private ImageButton stopButton;
    private ImageView detailPlayIcon;
    private AudioWaveView detailWaveView;
    private String detailSongId = "";
    private Song currentPlayingSong = null;
    private Song pendingExportSong = null;
    private String loadingSongId = "";
    private String pendingSongDetailId = "";
    private Artist currentArtistDetail = null;
    private MenuListItem currentGenreDetail = null;
    private SharedPreferences appPrefs;
    private UiLabelManager uiLabels;
    private DownloadManager downloadManager;
    private MediaController controller;
    private String currentLang = "en";
    private String activeBottomMenu = "list";
    private String lastHeading = "New songs";
    private String currentHomeTab = "new";
    private boolean showingDetail = false;
    private boolean showingHomeTabs = false;
    private boolean detailBackToPlaylist = false;
    private boolean currentListHasHomeBack = false;
    private boolean searchLoading = false;
    private boolean homeLoading = false;
    private boolean deviceLoading = false;
    private boolean randomLoading = false;
    private boolean homeRefreshFailed = false;
    private boolean deviceRefreshFailed = false;
    private boolean randomRefreshFailed = false;
    private boolean homeHasMore = true;
    private boolean deviceHasMore = true;
    private boolean deviceScanStarted = false;
    private boolean randomHasMore = true;
    private String randomListSeed = "";
    private int homeNextOffset = MUSIC_PAGE_SIZE;
    private int deviceNextOffset = 0;
    private int randomNextOffset = MUSIC_PAGE_SIZE;
    private boolean accountLoggedIn = false;
    private String accountName = "";
    private String accountEmail = "";
    private String accountAvatar = "";
    private boolean sleepTimerActive = false;
    private boolean sleepTimerExitApp = false;
    private boolean ratePromptVisible = false;
    private int sleepTimerIndex = 2;
    private long sleepTimerEndsAtMillis = 0L;
    private Runnable sleepTimerRunnable = null;
    private int loopMode = LOOP_MODE_ALL;
    private final Runnable playbackPositionRunnable = new Runnable() {
        @Override
        public void run() {
            if (playbackPositionBar != null && controller != null) {
                long duration = controller.getDuration();
                long position = Math.max(0L, controller.getCurrentPosition());
                playbackPositionBar.setProgress(duration > 0L
                        ? (int) Math.min(1000L, position * 1000L / duration)
                        : 0);
                if (playbackTimeView != null) {
                    playbackTimeView.setText(formatPlaybackTime(position) + " / "
                            + formatPlaybackTime(Math.max(0L, duration)));
                }
            }
            playbackPositionHandler.postDelayed(this, 500L);
        }
    };

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onPlaybackStateChanged(int playbackState) {
            if (playerBar != null && playbackState != Player.STATE_IDLE) {
                playerBar.setVisibility(View.VISIBLE);
            }
            if (playbackProgressBar != null) {
                playbackProgressBar.setVisibility(playbackState == Player.STATE_BUFFERING ? View.VISIBLE : View.GONE);
            }
            if (playbackState == Player.STATE_READY || playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
                setLoadingSong("");
            }
            updatePlayerState();
        }

        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            updatePlayerState();
        }

        @Override
        public void onMediaItemTransition(MediaItem mediaItem, int reason) {
            if (mediaItem == null) {
                return;
            }
            int playlistIndex = playlistManager.indexOf(mediaItem.mediaId);
            if (playlistIndex >= 0) {
                playlistManager.setCurrentIndex(playlistIndex);
                updateNowPlaying(playlistManager.current());
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 20);
        }
        imageLoader = new ImageLoader(this);
        repository = new MusicRepository(this);
        appPrefs = getSharedPreferences("heartbeat_music_app", MODE_PRIVATE);
        downloadManager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        restoreLocalPlaylist();
        restoreAddedDeviceSongs();
        monetizationManager = new MonetizationManager(this, appPrefs);
        monetizationManager.start();
        currentLang = appPrefs.getString("selected_lang", "en");
        uiLabels = new UiLabelManager(this, currentLang);
        accountLoggedIn = appPrefs.getBoolean("account_logged_in", false);
        accountName = appPrefs.getString("account_name", "");
        accountEmail = appPrefs.getString("account_email", "");
        if (accountLoggedIn) accountAvatar = appPrefs.getString("account_avatar", "");
        loopMode = Math.max(LOOP_MODE_OFF, Math.min(LOOP_MODE_SHUFFLE,
                appPrefs.getInt("loop_mode", LOOP_MODE_ALL)));
        setupMenuActions();
        buildUi();
        playbackPositionHandler.post(playbackPositionRunnable);
        connectController();
        loadLanguages();
        loadHome();
        boolean forceUiLabelRefresh = appPrefs.getBoolean("force_ui_label_refresh", false);
        if (forceUiLabelRefresh) {
            appPrefs.edit().remove("force_ui_label_refresh").apply();
        }
        refreshUiLabels(forceUiLabelRefresh);
    }

    private void refreshUiLabels(boolean forceRefresh) {
        if (!forceRefresh && !uiLabels.needsRefresh(currentLang, UI_LABEL_TTL_MS)) {
            return;
        }
        repository.loadUiLabels(currentLang, new MusicRepository.UiLabelCallback() {
            @Override
            public void onLabels(String language, String revision, org.json.JSONObject labelsByDefault) {
                boolean changed = uiLabels.update(language, revision, labelsByDefault);
                if (changed && language.equalsIgnoreCase(currentLang) && !isFinishing() && !isDestroyed()) {
                    runOnUiThread(MainActivity.this::recreate);
                }
            }

            @Override
            public void onError(String message) {
                // Keep the bundled English strings or the last cached language bundle.
            }
        });
    }

    private String tr(String defaultValue) {
        return uiLabels == null ? defaultValue : uiLabels.text(defaultValue);
    }

    private void setupMenuActions() {
        menuActions.clear();
        menuActions.add(new ProfileMenuAction());
        menuActions.add(new MusicListMenuAction());
        menuActions.add(new ArtistMenuAction());
        menuActions.add(new GenreMenuAction());
        menuActions.add(new MemoryMenuAction());
        menuActions.add(new TourismMenuAction());
        if ("mobile".equals(BuildConfig.FLAVOR)) {
            menuActions.add(new RateMenuAction());
        }
        menuActions.add(new ShareAppMenuAction());
        menuActions.add(new SleepTimerMenuAction());
        if (monetizationManager.isAvailable()) {
            menuActions.add(new RemoveAdsMenuAction());
        }
        menuActions.add(new OtherApplicationsMenuAction());
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(20), dp(12), dp(20), dp(12));
        header.setBackgroundColor(DARK);
        page.addView(header, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(headerRow, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout searchBar = new LinearLayout(this);
        searchBar.setGravity(Gravity.CENTER_VERTICAL);
        searchBar.setPadding(dp(12), 0, dp(8), 0);
        searchBar.setBackgroundColor(Color.rgb(36, 17, 11));
        headerRow.addView(searchBar, new LinearLayout.LayoutParams(0, dp(48), 1));

        languageButton = new LinearLayout(this);
        languageButton.setGravity(Gravity.CENTER);
        languageButton.setOrientation(LinearLayout.HORIZONTAL);
        languageButton.setPadding(dp(12), 0, dp(12), 0);
        languageButton.setBackgroundColor(Color.rgb(36, 17, 11));
        languageIcon = new ImageView(this);
        languageIcon.setImageResource(R.drawable.country);
        languageButton.addView(languageIcon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        languageText = new TextView(this);
        languageText.setText((currentLang == null || currentLang.isEmpty() ? "en" : currentLang).toUpperCase());
        languageText.setTextColor(Color.WHITE);
        languageText.setTextSize(13);
        languageText.setTypeface(Typeface.DEFAULT_BOLD);
        languageText.setPadding(dp(7), 0, 0, 0);
        languageButton.addView(languageText);
        LinearLayout.LayoutParams languageParams = new LinearLayout.LayoutParams(-2, dp(42));
        languageParams.setMargins(dp(8), 0, 0, 0);
        headerRow.addView(languageButton, languageParams);
        languageButton.setOnClickListener(view -> showLanguageChooser());

        searchInput = new EditText(this);
        searchInput.setSingleLine(true);
        searchInput.setHint(tr("Search songs, artists, albums..."));
        searchInput.setTextColor(Color.WHITE);
        searchInput.setHintTextColor(Color.rgb(255, 215, 196));
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchInput.setPadding(0, 0, dp(8), 0);
        searchInput.setBackgroundColor(Color.TRANSPARENT);
        searchBar.addView(searchInput, new LinearLayout.LayoutParams(0, -1, 1));
        searchInput.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                String query = view.getText().toString().trim();
                if (query.isEmpty()) {
                    loadHome();
                } else {
                    loadSearch(query);
                }
                return true;
            }
            return false;
        });
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                updateSearchActions();
            }

            @Override
            public void afterTextChanged(Editable editable) {
            }
        });

        searchLoadingIcon = new ImageView(this);
        searchLoadingIcon.setImageResource(R.drawable.waiting);
        searchLoadingIcon.setColorFilter(Color.WHITE);
        searchLoadingIcon.setVisibility(View.GONE);
        searchBar.addView(searchLoadingIcon, new LinearLayout.LayoutParams(dp(32), dp(32)));

        searchClearButton = new ImageButton(this);
        searchClearButton.setImageResource(R.drawable.delete_search);
        searchClearButton.setColorFilter(Color.WHITE);
        searchClearButton.setBackgroundColor(Color.TRANSPARENT);
        searchClearButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        searchClearButton.setPadding(dp(7), dp(7), dp(7), dp(7));
        searchClearButton.setVisibility(View.GONE);
        searchBar.addView(searchClearButton, new LinearLayout.LayoutParams(dp(38), dp(38)));
        searchClearButton.setOnClickListener(view -> {
            searchInput.setText("");
            loadHome();
        });

        searchMicButton = new ImageButton(this);
        searchMicButton.setImageResource(R.drawable.microphone);
        searchMicButton.setColorFilter(Color.WHITE);
        searchMicButton.setBackgroundColor(Color.TRANSPARENT);
        searchMicButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        searchMicButton.setPadding(dp(7), dp(7), dp(7), dp(7));
        searchBar.addView(searchMicButton, new LinearLayout.LayoutParams(dp(38), dp(38)));
        searchMicButton.setOnClickListener(view -> startVoiceSearch());

        progressBar = new ProgressBar(this);
        page.addView(progressBar, new LinearLayout.LayoutParams(-1, dp(3)));

        mainScrollView = new ScrollView(this);
        mainScrollView.setOnScrollChangeListener((view, scrollX, scrollY, oldScrollX, oldScrollY) -> {
            if (scrollY > oldScrollY && mainScrollView.getChildCount() > 0
                    && mainScrollView.getChildAt(0).getBottom() - (mainScrollView.getHeight() + scrollY) <= dp(180)) {
                View first = songList.getChildAt(0);
                if (first != null && first.getTag() instanceof MenuPager) {
                    ((MenuPager) first.getTag()).load();
                } else {
                    loadNextHomeTabPage();
                }
            }
        });
        songList = new LinearLayout(this);
        songList.setOrientation(LinearLayout.VERTICAL);
        songList.setPadding(dp(14), dp(14), dp(14), dp(14));
        mainScrollView.addView(songList);
        page.addView(mainScrollView, new LinearLayout.LayoutParams(-1, 0, 1));

        playerBar = new LinearLayout(this);
        playerBar.setOrientation(LinearLayout.VERTICAL);
        playerBar.setBackgroundColor(DARK);
        playerBar.setVisibility(View.GONE);
        page.addView(playerBar, new LinearLayout.LayoutParams(-1, dp(84)));

        playbackProgressBar = new ProgressBar(this);
        playbackProgressBar.setIndeterminate(true);
        playbackProgressBar.setVisibility(View.GONE);
        playerBar.addView(playbackProgressBar, new LinearLayout.LayoutParams(-1, dp(3)));

        LinearLayout playerContent = new LinearLayout(this);
        playerContent.setGravity(Gravity.CENTER_VERTICAL);
        playerContent.setPadding(dp(10), dp(10), dp(10), dp(10));
        playerBar.addView(playerContent, new LinearLayout.LayoutParams(-1, 0, 1));

        prevButton = new ImageButton(this);
        prevButton.setImageResource(R.drawable.prev);
        prevButton.setColorFilter(Color.WHITE);
        prevButton.setBackgroundColor(Color.rgb(36, 17, 11));
        prevButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        prevButton.setPadding(dp(9), dp(9), dp(9), dp(9));
        prevButton.setVisibility(View.GONE);
        LinearLayout.LayoutParams prevParams = new LinearLayout.LayoutParams(dp(40), dp(40));
        prevParams.setMargins(0, 0, dp(4), 0);
        playerContent.addView(prevButton, prevParams);
        prevButton.setOnClickListener(view -> playPreviousFromPlaylist());

        playPauseButton = new ImageButton(this);
        playPauseButton.setImageResource(android.R.drawable.ic_media_play);
        playPauseButton.setColorFilter(Color.WHITE);
        playPauseButton.setBackgroundColor(ACCENT);
        playPauseButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        playPauseButton.setPadding(dp(10), dp(10), dp(10), dp(10));
        playerContent.addView(playPauseButton, new LinearLayout.LayoutParams(dp(48), dp(48)));
        playPauseButton.setOnClickListener(view -> {
            if (controller == null) {
                return;
            }
            if (controller.isPlaying()) {
                controller.pause();
            } else {
                playbackProgressBar.setVisibility(View.VISIBLE);
                controller.play();
            }
            updatePlayerState();
        });

        nextButton = new ImageButton(this);
        nextButton.setImageResource(R.drawable.next);
        nextButton.setColorFilter(Color.WHITE);
        nextButton.setBackgroundColor(Color.rgb(36, 17, 11));
        nextButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        nextButton.setPadding(dp(9), dp(9), dp(9), dp(9));
        nextButton.setVisibility(View.GONE);
        LinearLayout.LayoutParams nextParams = new LinearLayout.LayoutParams(dp(40), dp(40));
        nextParams.setMargins(dp(4), 0, 0, 0);
        playerContent.addView(nextButton, nextParams);
        nextButton.setOnClickListener(view -> playNextFromPlaylist());

        LinearLayout nowPlayingBox = new LinearLayout(this);
        nowPlayingBox.setOrientation(LinearLayout.VERTICAL);
        nowPlayingBox.setGravity(Gravity.CENTER_VERTICAL);
        nowPlayingBox.setPadding(dp(12), 0, 0, 0);
        playerContent.addView(nowPlayingBox, new LinearLayout.LayoutParams(0, -2, 1));

        nowPlayingTitleView = new TextView(this);
        nowPlayingTitleView.setText(tr("Choose a song to play"));
        nowPlayingTitleView.setTextColor(Color.WHITE);
        nowPlayingTitleView.setTextSize(15);
        nowPlayingTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        nowPlayingTitleView.setSingleLine(true);
        nowPlayingBox.addView(nowPlayingTitleView);

        nowPlayingArtistView = new TextView(this);
        nowPlayingArtistView.setText("Heart Beat Play");
        nowPlayingArtistView.setTextColor(ACCENT);
        nowPlayingArtistView.setTextSize(13);
        nowPlayingArtistView.setSingleLine(true);
        nowPlayingBox.addView(nowPlayingArtistView);

        loopModeButton = new ImageButton(this);
        loopModeButton.setImageResource(loopModeIconRes());
        loopModeButton.setColorFilter(Color.WHITE);
        loopModeButton.setBackgroundColor(Color.rgb(36, 17, 11));
        loopModeButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        loopModeButton.setPadding(dp(9), dp(9), dp(9), dp(9));
        LinearLayout.LayoutParams loopParams = new LinearLayout.LayoutParams(dp(40), dp(40));
        loopParams.setMargins(dp(6), 0, 0, 0);
        playerContent.addView(loopModeButton, loopParams);
        loopModeButton.setOnClickListener(view -> showLoopModeDialog());

        playbackTimeView = bodyText("00:00 / 00:00", 12, Color.WHITE);
        playbackTimeView.setGravity(Gravity.CENTER);
        playbackTimeView.setSingleLine(true);
        playbackTimeView.setVisibility(isLandscapeLayout() ? View.VISIBLE : View.GONE);
        LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(-2, dp(40));
        timeParams.setMargins(dp(8), 0, dp(2), 0);
        playerContent.addView(playbackTimeView, timeParams);

        infoButton = new ImageButton(this);
        infoButton.setImageResource(R.drawable.info);
        infoButton.setColorFilter(Color.WHITE);
        infoButton.setBackgroundColor(Color.rgb(36, 17, 11));
        infoButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        infoButton.setPadding(dp(9), dp(9), dp(9), dp(9));
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(dp(40), dp(40));
        infoParams.setMargins(dp(6), 0, 0, 0);
        playerContent.addView(infoButton, infoParams);
        infoButton.setOnClickListener(view -> showCurrentPlayingDetail());

        stopButton = new ImageButton(this);
        stopButton.setImageResource(R.drawable.stop);
        stopButton.setColorFilter(Color.WHITE);
        stopButton.setBackgroundColor(Color.rgb(36, 17, 11));
        stopButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        stopButton.setPadding(dp(9), dp(9), dp(9), dp(9));
        LinearLayout.LayoutParams stopParams = new LinearLayout.LayoutParams(dp(40), dp(40));
        stopParams.setMargins(dp(6), 0, 0, 0);
        playerContent.addView(stopButton, stopParams);
        stopButton.setOnClickListener(view -> stopAndHidePlayer());

        playbackPositionBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        playbackPositionBar.setMax(1000);
        playbackPositionBar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        playbackPositionBar.setProgressBackgroundTintList(ColorStateList.valueOf(Color.rgb(67, 46, 39)));
        playerBar.addView(playbackPositionBar, new LinearLayout.LayoutParams(-1, dp(3)));

        bottomMenu = new LinearLayout(this);
        bottomMenu.setGravity(Gravity.CENTER);
        bottomMenu.setBackgroundColor(Color.rgb(36, 17, 11));
        configureBottomMenu();
        page.addView(bottomMenu, new LinearLayout.LayoutParams(-1, dp(64)));

        setContentView(root);
    }

    private void configureBottomMenu() {
        bottomMenu.removeAllViews();
        bottomMenuIcons.clear();
        bottomMenuLabels.clear();
        bottomMenu.addView(bottomMenuItem("list", "List Music", R.drawable.list_music, this::loadHome), new LinearLayout.LayoutParams(0, -1, 1));
        bottomMenu.addView(bottomMenuItem("playlist", "Playlist", R.drawable.playlist, this::renderPlaylistScreen), new LinearLayout.LayoutParams(0, -1, 1));
        bottomMenu.addView(bottomMenuItem("artists", "Artists", R.drawable.singer,
                () -> loadMenuItems("Artists", "artists", R.drawable.singer)), new LinearLayout.LayoutParams(0, -1, 1));
        if (isLandscapeLayout()) {
            bottomMenu.addView(bottomMenuItem("genres", "Genres", R.drawable.genre,
                    () -> loadMenuItems("Genres", "genres", R.drawable.genre)), new LinearLayout.LayoutParams(0, -1, 1));
            bottomMenu.addView(bottomMenuItem("travel", "Travel", R.drawable.tourism,
                    () -> loadMenuItems("Travel", "tourism", R.drawable.tourism)), new LinearLayout.LayoutParams(0, -1, 1));
        }
        bottomMenu.addView(bottomMenuItem("menu", "Menu", R.drawable.menu, this::showMainMenuPanel), new LinearLayout.LayoutParams(0, -1, 1));
    }

    private View bottomMenuItem(String key, String title, int iconRes, Runnable action) {
        String translatedTitle = tr(title);
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setPadding(0, dp(6), 0, dp(5));
        item.setContentDescription(translatedTitle);
        item.setFocusable(true);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(isBottomMenuItemActive(key) ? ACCENT : Color.WHITE);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        item.addView(icon, new LinearLayout.LayoutParams(dp(27), dp(27)));
        bottomMenuIcons.put(key, icon);

        TextView label = bodyText(translatedTitle, 11, isBottomMenuItemActive(key) ? ACCENT : Color.WHITE);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setPadding(0, dp(2), 0, 0);
        item.addView(label, new LinearLayout.LayoutParams(-1, -2));
        bottomMenuLabels.put(key, label);
        item.setOnClickListener(view -> action.run());
        return item;
    }

    private void setActiveBottomMenu(String key) {
        pendingSongDetailId = "";
        refreshSongLoadingViews();
        activeBottomMenu = key;
        String visibleKey = !isLandscapeLayout() && ("genres".equals(key) || "travel".equals(key)) ? "menu" : key;
        for (Map.Entry<String, ImageView> entry : bottomMenuIcons.entrySet()) {
            entry.getValue().setColorFilter(entry.getKey().equals(visibleKey) ? ACCENT : Color.WHITE);
        }
        for (Map.Entry<String, TextView> entry : bottomMenuLabels.entrySet()) {
            entry.getValue().setTextColor(entry.getKey().equals(visibleKey) ? ACCENT : Color.WHITE);
        }
    }

    private boolean isBottomMenuItemActive(String key) {
        return key.equals(activeBottomMenu)
                || (!isLandscapeLayout() && "menu".equals(key)
                && ("genres".equals(activeBottomMenu) || "travel".equals(activeBottomMenu)));
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        configureBottomMenu();
        if (playbackTimeView != null) {
            playbackTimeView.setVisibility(isLandscapeLayout() ? View.VISIBLE : View.GONE);
        }
        if (showingDetail && !detailSongId.isEmpty()) {
            int index = findSongIndex(detailSongId);
            if (index >= 0) {
                showSongDetail(currentSongs.get(index), index);
            }
        } else if (showingDetail && currentArtistDetail != null) {
            renderArtistDetail(currentArtistDetail, new ArrayList<>(currentSongs));
        } else if (showingDetail && currentGenreDetail != null) {
            renderGenreDetail(currentGenreDetail, new ArrayList<>(currentSongs));
        }
    }

    private void showMainMenuPanel() {
        String previousBottomMenu = activeBottomMenu;
        boolean[] menuItemSelected = new boolean[]{false};
        setActiveBottomMenu("menu");
        Dialog dialog = new Dialog(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(24), dp(18), dp(18));
        panel.setBackgroundColor(Color.WHITE);

        TextView title = bodyText(tr("Heartbeat Music"), 21, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(14));
        panel.addView(title);

        ScrollView menuScroll = new ScrollView(this);
        menuScroll.setFillViewport(true);
        menuScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout menuList = new LinearLayout(this);
        menuList.setOrientation(LinearLayout.VERTICAL);
        menuScroll.addView(menuList, new ScrollView.LayoutParams(-1, -2));
        panel.addView(menuScroll, new LinearLayout.LayoutParams(-1, 0, 1));

        for (MusicMenuAction action : menuActions) {
            menuList.addView(menuRow(action, dialog, menuItemSelected));
        }

        dialog.setContentView(panel);
        Runnable[] countdownUpdater = new Runnable[1];
        countdownUpdater[0] = () -> {
            if (!dialog.isShowing()) {
                return;
            }
            for (int i = 0; i < menuList.getChildCount(); i++) {
                View child = menuList.getChildAt(i);
                Object tag = child.getTag();
                if (tag instanceof TextView) {
                    ((TextView) tag).setText(sleepTimerActive
                            ? sleepTimerCountdownLabel()
                            : tr("Stop music or close the app later"));
                    break;
                }
            }
            sleepTimerHandler.postDelayed(countdownUpdater[0], 1000L);
        };
        dialog.setOnDismissListener(dismissed -> {
            sleepTimerHandler.removeCallbacks(countdownUpdater[0]);
            if (!menuItemSelected[0]) {
                setActiveBottomMenu(previousBottomMenu);
            }
        });
        Window window = dialog.getWindow();
        dialog.setOnShowListener(shownDialog -> {
            Window shownWindow = dialog.getWindow();
            if (shownWindow != null) {
                shownWindow.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                shownWindow.setGravity(Gravity.END);
                shownWindow.setLayout(dp(304), WindowManager.LayoutParams.MATCH_PARENT);
            }
        });
        if (window != null) {
            window.setGravity(Gravity.END);
        }
        dialog.show();
        sleepTimerHandler.post(countdownUpdater[0]);
    }

    private View menuRow(MusicMenuAction action, Dialog dialog, boolean[] menuItemSelected) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        row.setBackgroundColor(Color.rgb(255, 247, 242));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(10));
        row.setLayoutParams(params);

        FrameLayout iconBox = new FrameLayout(this);
        boolean profileAction = action instanceof ProfileMenuAction;
        boolean otherApplicationsAction = action instanceof OtherApplicationsMenuAction;
        iconBox.setBackgroundColor(profileAction && accountLoggedIn ? ACCENT : Color.rgb(16, 11, 9));
        row.addView(iconBox, new LinearLayout.LayoutParams(dp(38), dp(38)));

        ImageView icon = new ImageView(this);
        icon.setImageResource(profileAction && accountLoggedIn ? R.drawable.user_login : action.iconRes());
        if (!otherApplicationsAction) {
            icon.setColorFilter(action instanceof SleepTimerMenuAction && sleepTimerActive ? ACCENT : Color.WHITE);
        }
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        iconBox.addView(icon, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        if (profileAction && accountLoggedIn) bindAccountAvatar(iconBox, dialog, false);

        LinearLayout textBox = new LinearLayout(this);
        textBox.setOrientation(LinearLayout.VERTICAL);
        textBox.setPadding(dp(12), 0, 0, 0);
        row.addView(textBox, new LinearLayout.LayoutParams(0, -2, 1));

        TextView titleView = bodyText(tr(action.title()), 16, TEXT);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        textBox.addView(titleView);

        TextView subtitleView = bodyText(action instanceof SleepTimerMenuAction && sleepTimerActive
                ? sleepTimerCountdownLabel()
                : tr(action.subtitle()), 12, MUTED);
        subtitleView.setPadding(0, dp(4), 0, 0);
        textBox.addView(subtitleView);
        if (action instanceof SleepTimerMenuAction) {
            row.setTag(subtitleView);
        }
        row.setOnClickListener(view -> {
            menuItemSelected[0] = !otherApplicationsAction;
            dialog.dismiss();
            action.open(this);
        });
        return row;
    }

    void showOtherApplicationsDialog(String heading, int iconRes) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(dp(16), dp(8), dp(16), 0);
        scroll.addView(rows);

        TextView status = bodyText(tr("Loading applications..."), 16, MUTED);
        status.setPadding(dp(8), dp(16), dp(8), dp(16));
        rows.addView(status);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tr(heading))
                .setIcon(iconRes)
                .setView(scroll)
                .setNegativeButton(tr("Close"), null)
                .show();

        repository.loadMenuItems("other_apps", currentLang, true, 0, 0, new MusicRepository.MenuItemCallback() {
            @Override
            public void onItems(List<MenuListItem> items, boolean hasMore) {
                runOnUiThread(() -> {
                    if (!dialog.isShowing() || isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (items.isEmpty()) {
                        status.setText(tr("No data yet."));
                        return;
                    }
                    rows.removeView(status);
                    for (MenuListItem item : items) {
                        rows.addView(menuListItemRow(item, iconRes));
                    }
                    if ("tv".equals(BuildConfig.FLAVOR)) {
                        rows.getChildAt(0).requestFocus();
                    }
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    if (dialog.isShowing() && !isFinishing() && !isDestroyed()) {
                        status.setText(tr("Could not load applications. Please try again."));
                    }
                });
            }
        });
    }

    private String profileAvatarUrl(JSONObject user) {
        String value = user.isNull("avatar") ? "" : user.optString("avatar").trim();
        if (value.isEmpty()) return "";
        try {
            URL url = new URL(new URL(BuildConfig.MUSIC_API_BASE), value);
            return "https".equals(url.getProtocol()) ? url.toString() : "";
        } catch (java.net.MalformedURLException ignored) {
            return "";
        }
    }

    private void bindAccountAvatar(FrameLayout container, Dialog owner, boolean refresh) {
        // Keep the original icon underneath until the photo is actually available.
        ImageView photo = new ImageView(this);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setContentDescription(tr("Avatar"));
        container.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        imageLoader.load(accountAvatar, photo);
        if (!refresh && appPrefs.contains("account_avatar")) return;
        String email = accountEmail;
        repository.requestProfile(null, (result, expired, error) -> runOnUiThread(() -> {
            if (!owner.isShowing() || !accountLoggedIn || !email.equals(accountEmail)
                    || isFinishing() || isDestroyed() || result == null) return;
            JSONObject user = result.optJSONObject("user");
            if (user == null) return;
            String url = profileAvatarUrl(user);
            appPrefs.edit().putString("account_avatar", url).apply();
            if (url.equals(accountAvatar)) return;
            accountAvatar = url;
            photo.setTag(null);
            photo.setImageDrawable(null);
            imageLoader.load(url, photo);
        }));
    }

    private void clearAccount() {
        accountLoggedIn = false;
        accountName = "";
        accountEmail = "";
        accountAvatar = "";
        appPrefs.edit()
                .remove("account_avatar")
                .putBoolean("account_logged_in", false)
                .remove("account_name")
                .remove("account_email")
                .apply();
        repository.clearSession();
        if (playlistManager != localPlaylist && !categories.containsValue(playlistManager)) {
            stopAndHidePlayer();
            playlistManager = localPlaylist;
        }
        if (cloudPlaylist != null) {
            cloudPlaylist = null;
            if ("Playlist".equals(lastHeading)) renderPlaylistScreen();
        }
    }

    void showProfileDialog() {
        showProfileDialog(false, null);
    }

    private void showProfileDialog(boolean registerMode, Runnable afterLogin) {
        Dialog dialog = new Dialog(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(24), dp(18), dp(18));
        panel.setBackgroundColor(Color.WHITE);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.carrot_28);
        logo.setAdjustViewBounds(true);
        logo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        FrameLayout portrait = new FrameLayout(this);
        portrait.addView(logo, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(accountLoggedIn ? dp(96) : -1,
                accountLoggedIn ? dp(96) : dp(72));
        logoParams.gravity = Gravity.CENTER_HORIZONTAL;
        logoParams.setMargins(0, 0, 0, dp(10));
        panel.addView(portrait, logoParams);
        if (accountLoggedIn) bindAccountAvatar(portrait, dialog, true);

        TextView title = bodyText(tr(accountLoggedIn ? "Profile" : (registerMode ? "Create account" : "Sign in")), 21, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, dp(8));
        panel.addView(title);

        if (accountLoggedIn) {
            TextView name = bodyText(accountName.isEmpty() ? accountEmail : accountName, 17, TEXT);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            name.setGravity(Gravity.CENTER);
            panel.addView(name);
            TextView email = bodyText(accountEmail, 13, MUTED);
            email.setGravity(Gravity.CENTER);
            email.setPadding(0, dp(4), 0, dp(16));
            panel.addView(email);

            TextView edit = profileActionButton("Edit Profile", ACCENT, Color.WHITE);
            LinearLayout.LayoutParams editParams = new LinearLayout.LayoutParams(-1, dp(46));
            editParams.setMargins(0, 0, 0, dp(16));
            panel.addView(edit, editParams);
            edit.setOnClickListener(view -> {
                dialog.dismiss();
                loadProfileEditor();
            });

            TextView cloudTitle = bodyText(tr("Cloud playlists"), 16, ACCENT);
            cloudTitle.setTypeface(Typeface.DEFAULT_BOLD);
            cloudTitle.setPadding(0, 0, 0, dp(8));
            panel.addView(cloudTitle);

            LinearLayout cloudList = new LinearLayout(this);
            cloudList.setOrientation(LinearLayout.VERTICAL);
            panel.addView(cloudList, new LinearLayout.LayoutParams(-1, -2));
            cloudList.addView(loadingRow("Loading cloud playlists..."));
            repository.loadCloudPlaylists(new MusicRepository.CloudPlaylistCallback() {
                @Override
                public void onPlaylists(List<CloudPlaylist> playlists) {
                    runOnUiThread(() -> {
                        cloudList.removeAllViews();
                        if (playlists.isEmpty()) {
                            cloudList.addView(bodyText(tr("No cloud playlists yet."), 15, MUTED));
                            return;
                        }
                        for (CloudPlaylist playlist : playlists) {
                            View row = cloudPlaylistRow(playlist);
                            row.setFocusable(true);
                            row.setOnClickListener(view -> {
                                dialog.dismiss();
                                cloudPlaylist = playlist;
                                renderPlaylistScreen();
                            });
                            cloudList.addView(row);
                        }
                    });
                }

                @Override
                public void onSessionExpired() {
                    runOnUiThread(() -> {
                        if (!dialog.isShowing()) return;
                        dialog.dismiss();
                        clearAccount();
                        showProfileDialog();
                    });
                }

                @Override
                public void onError(String message) {
                    runOnUiThread(() -> {
                        cloudList.removeAllViews();
                        cloudList.addView(bodyText(message, 15, MUTED));
                    });
                }
            });

            TextView logout = profileActionButton("Sign out", Color.rgb(36, 17, 11), Color.WHITE);
            LinearLayout.LayoutParams logoutParams = new LinearLayout.LayoutParams(-1, dp(46));
            logoutParams.setMargins(0, dp(16), 0, 0);
            panel.addView(logout, logoutParams);
            logout.setOnClickListener(view -> {
                clearAccount();
                dialog.dismiss();
                Toast.makeText(this, tr("Signed out."), Toast.LENGTH_SHORT).show();
            });
        } else {
            LinearLayout tabs = new LinearLayout(this);
            tabs.setGravity(Gravity.CENTER);
            tabs.setPadding(0, 0, 0, dp(12));
            panel.addView(tabs, new LinearLayout.LayoutParams(-1, -2));
            TextView loginTab = profileActionButton("Login", registerMode ? Color.rgb(255, 240, 230) : ACCENT, registerMode ? ACCENT : Color.WHITE);
            TextView registerTab = profileActionButton("Register", registerMode ? ACCENT : Color.rgb(255, 240, 230), registerMode ? Color.WHITE : ACCENT);
            tabs.addView(loginTab, new LinearLayout.LayoutParams(0, dp(40), 1));
            LinearLayout.LayoutParams registerTabParams = new LinearLayout.LayoutParams(0, dp(40), 1);
            registerTabParams.setMargins(dp(8), 0, 0, 0);
            tabs.addView(registerTab, registerTabParams);
            loginTab.setOnClickListener(view -> {
                dialog.dismiss();
                showProfileDialog(false, afterLogin);
            });
            registerTab.setOnClickListener(view -> {
                dialog.dismiss();
                showProfileDialog(true, afterLogin);
            });

            EditText nameInput = null;
            if (registerMode) {
                nameInput = profileInput("Name", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME);
                panel.addView(nameInput, new LinearLayout.LayoutParams(-1, dp(48)));
            }
            EditText emailInput = profileInput("Email", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            LinearLayout.LayoutParams emailParams = new LinearLayout.LayoutParams(-1, dp(48));
            emailParams.setMargins(0, registerMode ? dp(10) : 0, 0, 0);
            panel.addView(emailInput, emailParams);
            EditText passwordInput = profileInput("Password", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            LinearLayout.LayoutParams passwordParams = new LinearLayout.LayoutParams(-1, dp(48));
            passwordParams.setMargins(0, dp(10), 0, 0);
            panel.addView(passwordInput, passwordParams);

            EditText confirmInput = null;
            if (registerMode) {
                confirmInput = profileInput("Confirm password", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                LinearLayout.LayoutParams confirmParams = new LinearLayout.LayoutParams(-1, dp(48));
                confirmParams.setMargins(0, dp(10), 0, 0);
                panel.addView(confirmInput, confirmParams);
            }

            TextView submit = profileActionButton(registerMode ? "Create account" : "Sign in", ACCENT, Color.WHITE);
            LinearLayout.LayoutParams submitParams = new LinearLayout.LayoutParams(-1, dp(46));
            submitParams.setMargins(0, dp(14), 0, 0);
            panel.addView(submit, submitParams);
            EditText finalNameInput = nameInput;
            EditText finalConfirmInput = confirmInput;
            submit.setOnClickListener(view -> {
                String name = finalNameInput == null || finalNameInput.getText() == null ? "" : finalNameInput.getText().toString().trim();
                String email = emailInput.getText() == null ? "" : emailInput.getText().toString().trim();
                String password = passwordInput.getText() == null ? "" : passwordInput.getText().toString();
                String confirm = finalConfirmInput == null || finalConfirmInput.getText() == null ? password : finalConfirmInput.getText().toString();
                if (email.isEmpty() || password.isEmpty()) {
                    Toast.makeText(this, tr("Please enter your email and password."), Toast.LENGTH_SHORT).show();
                    return;
                }
                if (registerMode && name.isEmpty()) {
                    Toast.makeText(this, tr("Please enter your name."), Toast.LENGTH_SHORT).show();
                    return;
                }
                submit.setEnabled(false);
                submit.setText(registerMode ? "Creating account..." : "Signing in...");
                MusicRepository.AccountCallback callback = new MusicRepository.AccountCallback() {
                    @Override
                    public void onAccount(String name, String email) {
                        runOnUiThread(() -> {
                            accountLoggedIn = true;
                            accountName = name == null ? "" : name;
                            accountEmail = email == null ? "" : email;
                            accountAvatar = "";
                            appPrefs.edit()
                                    .remove("account_avatar")
                                    .putBoolean("account_logged_in", true)
                                    .putString("account_name", accountName)
                                    .putString("account_email", accountEmail)
                                    .apply();
                            dialog.dismiss();
                            if (afterLogin != null) afterLogin.run();
                            else showProfileDialog();
                        });
                    }

                    @Override
                    public void onError(String message) {
                        runOnUiThread(() -> {
                            submit.setEnabled(true);
                            submit.setText(registerMode ? "Create account" : "Sign in");
                            Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                        });
                    }
                };
                if (registerMode) {
                    repository.register(name, email, password, confirm, callback);
                } else {
                    repository.login(email, password, callback);
                }
            });
        }

        ScrollView profileScroll = new ScrollView(this);
        profileScroll.setFillViewport(true);
        profileScroll.addView(panel);
        dialog.setContentView(profileScroll);
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.END);
            window.setLayout(dp(330), WindowManager.LayoutParams.MATCH_PARENT);
        }
    }

    private void loadProfileEditor() {
        AlertDialog loading = new AlertDialog.Builder(this).setMessage(tr("Loading profile..."))
                .setNegativeButton(android.R.string.cancel, null).show();
        repository.requestProfile(null, sessionResult(loading, this::loadProfileEditor, result -> {
            JSONObject user = result.optJSONObject("user");
            if (user == null) {
                Toast.makeText(this, tr("Request failed. Please try again."), Toast.LENGTH_LONG).show();
                return;
            }
            showProfileEditor(user);
        }));
    }

    private EditText profileField(LinearLayout form, String label, String value, int type) {
        TextView caption = bodyText(tr(label), 13, MUTED);
        caption.setPadding(0, dp(12), 0, dp(4));
        form.addView(caption);
        EditText field = profileInput(label, type);
        field.setMinHeight(dp(48));
        field.setText(value);
        field.setId(View.generateViewId());
        caption.setLabelFor(field.getId());
        form.addView(field, new LinearLayout.LayoutParams(-1, -2));
        return field;
    }

    private void showProfileEditor(JSONObject user) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), 0, dp(20), dp(16));
        form.setBackgroundColor(CARD);
        scroll.addView(form);
        EditText name = profileField(form, "Name", user.optString("name"),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME);
        EditText email = profileField(form, "Email", user.optString("email"), InputType.TYPE_NULL);
        email.setEnabled(false);
        email.setTextColor(MUTED);
        EditText phone = profileField(form, "Phone", user.optString("phone"), InputType.TYPE_CLASS_PHONE);
        EditText birthday = profileField(form, "Birthday", user.optString("birthday"), InputType.TYPE_NULL);
        birthday.setFocusable(false);
        birthday.setOnClickListener(view -> {
            Calendar date = Calendar.getInstance();
            String value = birthday.getText().toString();
            if (value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
                date.set(Integer.parseInt(value.substring(0, 4)), Integer.parseInt(value.substring(5, 7)) - 1,
                        Integer.parseInt(value.substring(8)));
            }
            android.app.DatePickerDialog picker = new android.app.DatePickerDialog(this,
                    (v, year, month, day) -> birthday.setText(String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day)),
                    date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH));
            picker.getDatePicker().setMaxDate(System.currentTimeMillis());
            picker.setButton(AlertDialog.BUTTON_NEUTRAL, tr("Clear"), (d, w) -> birthday.setText(""));
            picker.show();
        });

        Map<String, String> sexes = new LinkedHashMap<>();
        sexes.put("", tr("Not specified"));
        sexes.put("male", tr("Male"));
        sexes.put("female", tr("Female"));
        EditText sex = profileChoice(form, "Sex", user.optString("sex"), sexes);
        Map<String, String> languageNames = new LinkedHashMap<>();
        languageNames.put("", tr("Not specified"));
        for (MusicLanguage language : languages) {
            if (!language.lang.isEmpty()) languageNames.put(language.lang, language.label());
        }
        EditText language = profileChoice(form, "Language", user.optString("lang"), languageNames);
        TextView avatarLabel = bodyText(tr("Avatar"), 13, MUTED);
        avatarLabel.setPadding(0, dp(12), 0, dp(4));
        form.addView(avatarLabel);
        LinearLayout avatarRow = new LinearLayout(this);
        avatarRow.setGravity(Gravity.CENTER_VERTICAL);
        form.addView(avatarRow);
        ImageView preview = new ImageView(this);
        preview.setContentDescription(tr("Avatar"));
        preview.setBackgroundColor(BG);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setImageResource(R.drawable.profile);
        avatarRow.addView(preview, new LinearLayout.LayoutParams(dp(96), dp(96)));
        imageLoader.load(profileAvatarUrl(user), preview);
        LinearLayout photoActions = new LinearLayout(this);
        photoActions.setOrientation(LinearLayout.VERTICAL);
        photoActions.setPadding(dp(10), 0, 0, 0);
        avatarRow.addView(photoActions, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout capture = iconActionButton("Take photo", R.drawable.photo_camera);
        LinearLayout pick = iconActionButton("Upload image", R.drawable.image_upload);
        photoActions.addView(capture, new LinearLayout.LayoutParams(-1, dp(46)));
        LinearLayout.LayoutParams pickParams = new LinearLayout.LayoutParams(-1, dp(46));
        pickParams.topMargin = dp(6);
        photoActions.addView(pick, pickParams);
        EditText address = profileField(form, "Address", user.optString("address"),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        address.setSingleLine(false);
        address.setMinLines(2);
        address.setGravity(Gravity.TOP | Gravity.START);
        address.setPadding(dp(12), dp(10), dp(12), dp(10));

        LinearLayout locate = iconActionButton("Current location", R.drawable.current_location);
        LinearLayout.LayoutParams locateParams = new LinearLayout.LayoutParams(-1, dp(46));
        locateParams.topMargin = dp(6);
        form.addView(locate, locateParams);
        AlertDialog editor = new AlertDialog.Builder(this).setTitle(tr("Edit Profile")).setView(scroll)
                .setNegativeButton(android.R.string.cancel, (d, w) -> showProfileDialog())
                .setPositiveButton(tr("Save"), null).setOnCancelListener(d -> showProfileDialog()).show();
        ProfileMedia media = new ProfileMedia(editor, preview, address);
        profileMedia = media;
        capture.setOnClickListener(view -> media.choosePhoto(true));
        pick.setOnClickListener(view -> media.choosePhoto(false));
        locate.setOnClickListener(view -> media.requestLocation());
        editor.setOnDismissListener(dialog -> media.close());
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String displayName = name.getText().toString().trim();
            if (displayName.isEmpty()) {
                name.requestFocus();
                name.setError(tr("Enter your name."));
                return;
            }
            Map<String, String> fields = new LinkedHashMap<>();
            fields.put("name", displayName);
            fields.put("phone", phone.getText().toString().trim());
            fields.put("birthday", birthday.getText().toString());
            fields.put("sex", (String) sex.getTag());
            fields.put("lang", (String) language.getTag());
            if (media.photo != null) fields.put("avatar_jpeg", media.photo.jpeg);
            fields.put("address", address.getText().toString().trim());
            fields.entrySet().removeIf(entry -> entry.getValue().equals(user.optString(entry.getKey())));
            if (fields.isEmpty()) {
                editor.dismiss();
                showProfileDialog();
                return;
            }
            view.setEnabled(false);
            capture.setEnabled(false);
            pick.setEnabled(false);
            locate.setEnabled(false);
            editor.setCancelable(false);
            editor.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
            editor.getButton(AlertDialog.BUTTON_POSITIVE).setText(tr("Saving..."));
            repository.requestProfile(fields, (result, expired, error) -> runOnUiThread(() -> {
                if (!editor.isShowing() || isFinishing() || isDestroyed()) return;
                if (expired) {
                    editor.dismiss();
                    clearAccount();
                    showProfileDialog(false, this::loadProfileEditor);
                    return;
                }
                JSONObject saved = result == null ? null : result.optJSONObject("user");
                if (saved == null) {
                    editor.setCancelable(true);
                    capture.setEnabled(true);
                    pick.setEnabled(true);
                    locate.setEnabled(true);
                    editor.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
                    editor.getButton(AlertDialog.BUTTON_POSITIVE).setText(tr("Save"));
                    view.setEnabled(true);
                    Toast.makeText(this, error.isEmpty() ? tr("Request failed. Please try again.") : error, Toast.LENGTH_LONG).show();
                    return;
                }
                accountName = saved.optString("name", displayName);
                accountEmail = saved.optString("email", accountEmail);
                accountAvatar = profileAvatarUrl(saved);
                if (media.photo != null && !accountAvatar.isEmpty()) {
                    imageLoader.rememberAvatar(accountAvatar, media.photo.preview);
                }
                appPrefs.edit().putString("account_name", accountName).putString("account_email", accountEmail)
                        .putString("account_avatar", accountAvatar).apply();
                editor.dismiss();
                Toast.makeText(this, tr("Profile updated."), Toast.LENGTH_SHORT).show();
                showProfileDialog();
            }));
        });
    }

    private final class ProfileMedia {
        final AlertDialog editor;
        final ImageView preview;
        final EditText address;
        AvatarPhoto photo;
        File cameraFile;
        Uri cameraUri;
        CancellationSignal locationRequest;
        AlertDialog pending;

        ProfileMedia(AlertDialog editor, ImageView preview, EditText address) {
            this.editor = editor;
            this.preview = preview;
            this.address = address;
        }

        void close() {
            if (profileMedia == this) profileMedia = null;
            if (locationRequest != null) locationRequest.cancel();
            if (pending != null) pending.dismiss();
            if (cameraFile != null) cameraFile.delete();
        }

        void choosePhoto(boolean capture) {
            try {
                if (capture) {
                    File folder = new File(getCacheDir(), "profile-camera");
                    if (!folder.isDirectory() && !folder.mkdirs()) throw new java.io.IOException();
                    cameraFile = File.createTempFile("avatar-", ".jpg", folder);
                    cameraUri = FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".avatar", cameraFile);
                    Intent camera = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                    camera.putExtra(MediaStore.EXTRA_OUTPUT, cameraUri);
                    camera.setClipData(ClipData.newRawUri("avatar", cameraUri));
                    camera.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    startActivityForResult(camera, AVATAR_CAMERA);
                } else {
                    Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
                            .addCategory(Intent.CATEGORY_OPENABLE);
                    startActivityForResult(pick, AVATAR_PICKER);
                }
            } catch (Exception e) {
                if (cameraFile != null) cameraFile.delete();
                Toast.makeText(MainActivity.this, tr("Could not open camera or image picker."), Toast.LENGTH_LONG).show();
            }
        }

        void receivePhoto(int request, int result, Intent data) {
            Uri uri = request == AVATAR_CAMERA ? cameraUri : data == null ? null : data.getData();
            File temp = cameraFile;
            cameraFile = null;
            cameraUri = null;
            if (result != RESULT_OK || uri == null || !"content".equals(uri.getScheme())) {
                if (temp != null) temp.delete();
                return;
            }
            pending = new AlertDialog.Builder(MainActivity.this).setMessage(tr("Preparing image...")).setCancelable(false).show();
            new Thread(() -> {
                try {
                    AvatarPhoto processed = new AvatarPhoto(getContentResolver(), uri);
                    runOnUiThread(() -> {
                        if (!editor.isShowing() || profileMedia != this) return;
                        pending.dismiss();
                        photo = processed;
                        preview.setTag(null);
                        preview.setImageBitmap(photo.preview);
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        if (profileMedia != this) return;
                        pending.dismiss();
                        Toast.makeText(MainActivity.this, tr("Could not read this image."), Toast.LENGTH_LONG).show();
                    });
                } finally {
                    if (temp != null) temp.delete();
                }
            }).start();
        }

        void requestLocation() {
            if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION}, PROFILE_LOCATION);
                return;
            }
            LocationManager manager = (LocationManager) getSystemService(LOCATION_SERVICE);
            CancellationSignal request = new CancellationSignal();
            locationRequest = request;
            pending = new AlertDialog.Builder(MainActivity.this).setMessage(tr("Finding your address..."))
                    .setNegativeButton(android.R.string.cancel, (d, w) -> request.cancel())
                    .setOnCancelListener(d -> request.cancel()).show();
            address.postDelayed(() -> finishLocation(request, null), 20000);
            try {
                boolean precise = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
                String provider = manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                        ? LocationManager.NETWORK_PROVIDER : precise ? LocationManager.GPS_PROVIDER : null;
                if (provider == null || !manager.isProviderEnabled(provider)) {
                    finishLocation(request, null);
                    return;
                }
                LocationManagerCompat.getCurrentLocation(manager, provider, request, MainActivity.this::runOnUiThread, location -> {
                    if (request.isCanceled()) return;
                    if (location == null) {
                        finishLocation(request, null);
                        return;
                    }
                    new Thread(() -> {
                        double lat = location.getLatitude(), lng = location.getLongitude();
                        String line = null;
                        try {
                            if (Geocoder.isPresent()) {
                                List<Address> matches = new Geocoder(MainActivity.this, Locale.getDefault()).getFromLocation(lat, lng, 1);
                                if (matches != null && !matches.isEmpty()) line = matches.get(0).getAddressLine(0);
                            }
                        } catch (Exception ignored) {
                            // The device may not have a working reverse geocoder.
                        }
                        String result = line;
                        runOnUiThread(() -> finishLocation(request, result));
                    }).start();
                });
            } catch (RuntimeException e) {
                finishLocation(request, null);
            }
        }

        void finishLocation(CancellationSignal request, String line) {
            if (request.isCanceled() || request != locationRequest || profileMedia != this) return;
            request.cancel();
            pending.dismiss();
            if (line == null || line.trim().isEmpty()) {
                Toast.makeText(MainActivity.this, tr("Location unavailable. Enter your address manually."), Toast.LENGTH_LONG).show();
            } else {
                address.setText(line);
                address.setSelection(address.length());
            }
        }
    }

    private EditText profileChoice(LinearLayout form, String label, String value, Map<String, String> options) {
        if (!options.containsKey(value)) options.put(value, value);
        EditText field = profileField(form, label, options.get(value), InputType.TYPE_NULL);
        field.setTag(value);
        field.setFocusable(false);
        field.setCompoundDrawablesWithIntrinsicBounds(0, 0, android.R.drawable.arrow_down_float, 0);
        List<String> codes = new ArrayList<>(options.keySet());
        field.setOnClickListener(view -> new AlertDialog.Builder(this).setTitle(tr(label))
                .setSingleChoiceItems(options.values().toArray(new String[0]), codes.indexOf(field.getTag()), (dialog, index) -> {
                    field.setTag(codes.get(index));
                    field.setText(options.get(codes.get(index)));
                    dialog.dismiss();
                }).setNegativeButton(android.R.string.cancel, null).show());
        return field;
    }

    private EditText profileInput(String hint, int inputType) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(tr(hint));
        input.setInputType(inputType);
        input.setTextColor(TEXT);
        input.setHintTextColor(MUTED);
        input.setPadding(dp(12), 0, dp(12), 0);
        input.setBackgroundColor(Color.rgb(255, 247, 242));
        return input;
    }

    private TextView profileActionButton(String text, int background, int color) {
        TextView button = bodyText(tr(text), 15, color);
        button.setGravity(Gravity.CENTER);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setBackgroundColor(background);
        return button;
    }

    private View cloudPlaylistRow(CloudPlaylist playlist) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackgroundColor(Color.rgb(255, 247, 242));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(8));
        row.setLayoutParams(params);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.playlist);
        icon.setColorFilter(Color.WHITE);
        icon.setBackgroundColor(ACCENT);
        icon.setPadding(dp(9), dp(9), dp(9), dp(9));
        row.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout textBox = new LinearLayout(this);
        textBox.setOrientation(LinearLayout.VERTICAL);
        textBox.setPadding(dp(12), 0, 0, 0);
        row.addView(textBox, new LinearLayout.LayoutParams(0, -2, 1));

        TextView name = bodyText(playlist.name.isEmpty() ? tr("Playlist") : playlist.name, 15, TEXT);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        textBox.addView(name);
        String subtitle = playlist.songCount + " songs";
        if (!playlist.description.isEmpty()) {
            subtitle += " · " + playlist.description;
        }
        textBox.addView(bodyText(subtitle, 12, MUTED));
        return row;
    }

    void showSleepTimerDialog() {
        Dialog dialog = new Dialog(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(22), dp(18), dp(18));
        panel.setBackgroundColor(BG);

        TextView title = bodyText(tr("Sleep Timer"), 21, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(14));
        panel.addView(title);

        Switch activeSwitch = new Switch(this);
        activeSwitch.setText(tr("Enable"));
        activeSwitch.setTextColor(TEXT);
        activeSwitch.setTextSize(16);
        activeSwitch.setTypeface(Typeface.DEFAULT_BOLD);
        activeSwitch.setPadding(0, 0, 0, dp(14));
        activeSwitch.setChecked(sleepTimerActive);
        panel.addView(activeSwitch, new LinearLayout.LayoutParams(-1, -2));

        TextView timeLabel = bodyText(sleepTimerLabel(), 16, ACCENT);
        timeLabel.setTypeface(Typeface.DEFAULT_BOLD);
        timeLabel.setPadding(0, 0, 0, dp(10));
        panel.addView(timeLabel);

        SeekBar timerSlider = new SeekBar(this);
        timerSlider.setMax(SLEEP_TIMER_MINUTES.length - 1);
        timerSlider.setProgress(sleepTimerIndex);
        panel.addView(timerSlider, new LinearLayout.LayoutParams(-1, -2));

        TextView actionLabel = bodyText(tr("When time is up"), 15, TEXT);
        actionLabel.setTypeface(Typeface.DEFAULT_BOLD);
        actionLabel.setPadding(0, dp(16), 0, dp(8));
        panel.addView(actionLabel);

        RadioGroup actionGroup = new RadioGroup(this);
        actionGroup.setOrientation(RadioGroup.VERTICAL);
        RadioButton stopMusic = new RadioButton(this);
        stopMusic.setId(1001);
        stopMusic.setText(tr("Stop music"));
        stopMusic.setTextColor(TEXT);
        stopMusic.setTextSize(15);
        actionGroup.addView(stopMusic);
        RadioButton closeApp = new RadioButton(this);
        closeApp.setId(1002);
        closeApp.setText(tr("Close app"));
        closeApp.setTextColor(TEXT);
        closeApp.setTextSize(15);
        actionGroup.addView(closeApp);
        actionGroup.check(sleepTimerExitApp ? 1002 : 1001);
        panel.addView(actionGroup, new LinearLayout.LayoutParams(-1, -2));

        activeSwitch.setOnCheckedChangeListener((button, checked) -> {
            sleepTimerActive = checked;
            if (checked) {
                scheduleSleepTimer();
                Toast.makeText(this, tr("Sleep timer enabled."), Toast.LENGTH_SHORT).show();
            } else {
                cancelSleepTimer();
                Toast.makeText(this, tr("Sleep timer disabled."), Toast.LENGTH_SHORT).show();
            }
        });
        timerSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                sleepTimerIndex = progress;
                timeLabel.setText(sleepTimerLabel());
                if (sleepTimerActive && fromUser) {
                    scheduleSleepTimer();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        actionGroup.setOnCheckedChangeListener((group, checkedId) -> {
            sleepTimerExitApp = checkedId == 1002;
            if (sleepTimerActive) {
                scheduleSleepTimer();
            }
        });

        dialog.setContentView(panel);
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(dp(320), WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    private String sleepTimerLabel() {
        int minutes = SLEEP_TIMER_MINUTES[Math.max(0, Math.min(sleepTimerIndex, SLEEP_TIMER_MINUTES.length - 1))];
        if (minutes < 60) {
            return minutes + " min";
        }
        return (minutes / 60) + " hr";
    }

    private String sleepTimerCountdownLabel() {
        long totalSeconds = Math.max(0L, sleepTimerEndsAtMillis - System.currentTimeMillis() + 999L) / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds);
    }

    private void scheduleSleepTimer() {
        cancelSleepTimerRunnableOnly();
        sleepTimerActive = true;
        int minutes = SLEEP_TIMER_MINUTES[Math.max(0, Math.min(sleepTimerIndex, SLEEP_TIMER_MINUTES.length - 1))];
        sleepTimerEndsAtMillis = System.currentTimeMillis() + minutes * 60L * 1000L;
        sleepTimerRunnable = () -> {
            sleepTimerActive = false;
            sleepTimerEndsAtMillis = 0L;
            stopAndHidePlayer();
            if (sleepTimerExitApp) {
                if (Build.VERSION.SDK_INT >= 21) {
                    finishAndRemoveTask();
                } else {
                    finish();
                }
            } else {
                Toast.makeText(this, tr("Music stopped by sleep timer."), Toast.LENGTH_SHORT).show();
            }
        };
        sleepTimerHandler.postDelayed(sleepTimerRunnable, minutes * 60L * 1000L);
    }

    private void cancelSleepTimer() {
        sleepTimerActive = false;
        sleepTimerEndsAtMillis = 0L;
        cancelSleepTimerRunnableOnly();
    }

    private void cancelSleepTimerRunnableOnly() {
        if (sleepTimerRunnable != null) {
            sleepTimerHandler.removeCallbacks(sleepTimerRunnable);
            sleepTimerRunnable = null;
        }
    }

    private void connectController() {
        SessionToken sessionToken = new SessionToken(this, new ComponentName(this, MusicPlaybackService.class));
        ListenableFuture<MediaController> controllerFuture = new MediaController.Builder(this, sessionToken).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                controller = controllerFuture.get();
                controller.addListener(playerListener);
                applyLoopModeToController();
                updatePlayerState();
            } catch (Exception e) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }, MoreExecutors.directExecutor());
    }

    private void loadLanguages() {
        repository.loadLanguages(new MusicRepository.LanguageCallback() {
            @Override
            public void onLanguages(List<MusicLanguage> result) {
                runOnUiThread(() -> {
                    languages.clear();
                    languages.addAll(result);
                    updateSelectedLanguageUi(findLanguage(currentLang));
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void showLanguageChooser() {
        Dialog dialog = new Dialog(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(24), dp(18), dp(18));
        panel.setBackgroundColor(BG);

        TextView title = bodyText(tr("Country + Language"), 20, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(14));
        panel.addView(title);

        ScrollView scroll = new ScrollView(this);
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(rows);
        panel.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        for (MusicLanguage language : prioritizedLanguages()) {
            rows.addView(languageRow(language, dialog));
        }

        if (languages.isEmpty()) {
            TextView empty = bodyText(tr("Loading languages..."), 15, MUTED);
            empty.setPadding(dp(8), dp(22), dp(8), dp(22));
            rows.addView(empty);
        }

        dialog.setContentView(panel);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(dp(304), WindowManager.LayoutParams.MATCH_PARENT);
            window.setGravity(Gravity.END);
        }
        dialog.show();
        Window shownWindow = dialog.getWindow();
        if (shownWindow != null) {
            shownWindow.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            shownWindow.setLayout(dp(304), WindowManager.LayoutParams.MATCH_PARENT);
            shownWindow.setGravity(Gravity.END);
        }
    }

    private List<MusicLanguage> prioritizedLanguages() {
        List<MusicLanguage> ordered = new ArrayList<>(languages);
        String selected = currentLang == null || currentLang.isEmpty() ? "en" : currentLang;
        String system = Locale.getDefault().getLanguage();
        ordered.sort((left, right) -> Integer.compare(languagePriority(left, selected, system), languagePriority(right, selected, system)));
        return ordered;
    }

    private int languagePriority(MusicLanguage language, String selected, String system) {
        String lang = language.lang == null ? "" : language.lang;
        if (lang.equalsIgnoreCase(selected)) {
            return 0;
        }
        if (!system.isEmpty() && lang.equalsIgnoreCase(system)) {
            return 1;
        }
        return 2;
    }

    private View languageRow(MusicLanguage language, Dialog dialog) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        row.setBackgroundColor(currentLang.equals(language.lang) ? Color.rgb(255, 240, 230) : CARD);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(10));
        row.setLayoutParams(params);

        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackgroundColor(Color.rgb(16, 11, 9));
        row.addView(iconBox, new LinearLayout.LayoutParams(dp(42), dp(42)));

        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iconBox.addView(icon, new LinearLayout.LayoutParams(dp(28), dp(28)));
        if (language.icon == null || language.icon.isEmpty()) {
            icon.setImageResource(R.drawable.country);
            icon.setColorFilter(Color.WHITE);
        } else {
            icon.clearColorFilter();
            imageLoader.load(language.icon, icon);
        }

        LinearLayout textBox = new LinearLayout(this);
        textBox.setOrientation(LinearLayout.VERTICAL);
        textBox.setPadding(dp(12), 0, 0, 0);
        row.addView(textBox, new LinearLayout.LayoutParams(0, -2, 1));

        TextView name = bodyText(language.name.isEmpty() ? language.label() : language.name, 16, TEXT);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        textBox.addView(name);

        String secondary = language.country.isEmpty() ? language.lang.toUpperCase() : language.country.toUpperCase() + " · " + language.lang.toUpperCase();
        TextView code = bodyText(secondary, 12, MUTED);
        code.setPadding(0, dp(3), 0, 0);
        textBox.addView(code);

        row.setOnClickListener(view -> {
            currentLang = language.lang == null || language.lang.isEmpty() ? "en" : language.lang;
            appPrefs.edit()
                    .putString("selected_lang", currentLang)
                    .putBoolean("force_ui_label_refresh", true)
                    .apply();
            dialog.dismiss();
            homeRefreshFailed = false;
            deviceRefreshFailed = false;
            randomRefreshFailed = false;
            uiLabels.activateLanguage(currentLang);
            recreate();
        });
        return row;
    }

    private MusicLanguage findLanguage(String lang) {
        for (MusicLanguage language : languages) {
            if (language.lang.equals(lang)) {
                return language;
            }
        }
        return null;
    }

    private void updateSelectedLanguageUi(MusicLanguage language) {
        String lang = currentLang == null || currentLang.isEmpty() ? "en" : currentLang;
        languageText.setText(lang.toUpperCase());
        if (language == null || language.icon == null || language.icon.isEmpty()) {
            languageIcon.setImageResource(R.drawable.country);
        } else {
            imageLoader.load(language.icon, languageIcon);
        }
    }

    private void updateSearchActions() {
        if (searchInput == null || searchClearButton == null) {
            return;
        }
        boolean hasText = searchInput.getText() != null && searchInput.getText().toString().trim().length() > 0;
        searchClearButton.setVisibility(hasText && !searchLoading ? View.VISIBLE : View.GONE);
        if (searchMicButton != null) {
            searchMicButton.setEnabled(!searchLoading);
            searchMicButton.setAlpha(searchLoading ? 0.45f : 1f);
        }
    }

    private void setSearchLoading(boolean loading) {
        searchLoading = loading;
        if (searchInput != null) {
            searchInput.setEnabled(!loading);
            searchInput.setAlpha(loading ? 0.65f : 1f);
        }
        if (searchLoadingIcon != null) {
            searchLoadingIcon.setVisibility(loading ? View.VISIBLE : View.GONE);
        }
        updateSearchActions();
    }

    private void startVoiceSearch() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 21);
            return;
        }
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Search songs");
        try {
            startActivityForResult(intent, VOICE_SEARCH_REQUEST);
        } catch (Exception e) {
            Toast.makeText(this, tr("Voice search is not supported on this device."), Toast.LENGTH_SHORT).show();
        }
    }

    private void loadHome() {
        loadHome(false);
    }

    private void loadHome(boolean forceRefresh) {
        setActiveBottomMenu("list");
        if (homeLoading) {
            currentHomeTab = "new";
            if (homeSongs.isEmpty()) {
                progressBar.setVisibility(View.VISIBLE);
                showListLoading("Loading new songs...");
            } else {
                renderHomeTabs("new");
            }
            return;
        }
        homeLoading = true;
        homeHasMore = true;
        showingDetail = false;
        showingHomeTabs = true;
        detailBackToPlaylist = false;
        currentListHasHomeBack = false;
        currentHomeTab = "new";
        progressBar.setVisibility(View.VISIBLE);
        showListLoading("Loading new songs...");
        repository.loadHome(currentLang, forceRefresh, new MusicRepository.Callback() {
            @Override
            public void onSongs(List<Song> songs) {
                applyHomeSongs(songs, false, true);
            }

            @Override
            public void onCachedSongs(List<Song> songs, boolean refreshing) {
                applyHomeSongs(songs, refreshing, !refreshing);
            }

            @Override
            public void onCacheRefreshFailed(String message) {
                showHomeTabRefreshFailure("new", message);
            }

            @Override
            public void onError(String message) {
                showHomeTabRefreshFailure("new", message);
            }
        });
    }

    private void applyHomeSongs(List<Song> songs, boolean refreshing, boolean clearRefreshFailure) {
        runOnUiThread(() -> {
            homeLoading = refreshing;
            if (clearRefreshFailure) {
                homeRefreshFailed = false;
            }
            homeSongs.clear();
            homeSongs.addAll(songs);
            homeHasMore = songs.size() == MUSIC_PAGE_SIZE;
            homeNextOffset = MUSIC_PAGE_SIZE;
            deviceSongs.clear();
            deviceHasMore = true;
            deviceNextOffset = 0;
            randomSongs.clear();
            randomHasMore = true;
            randomNextOffset = MUSIC_PAGE_SIZE;
            randomListSeed = "";
            if ("new".equals(currentHomeTab)) {
                renderHomeTabs("new");
            }
        });
    }

    private void loadRandomSongs() {
        if (randomLoading) {
            return;
        }
        randomLoading = true;
        randomHasMore = true;
        randomListSeed = Long.toString(System.currentTimeMillis());
        progressBar.setVisibility(View.VISIBLE);
        showListLoading("Loading random songs...");
        repository.loadRandom(currentLang, randomListSeed, 0, new MusicRepository.Callback() {
            @Override
            public void onSongs(List<Song> songs) {
                runOnUiThread(() -> {
                    randomLoading = false;
                    randomRefreshFailed = false;
                    randomSongs.clear();
                    randomSongs.addAll(songs);
                    randomHasMore = songs.size() == MUSIC_PAGE_SIZE;
                    randomNextOffset = MUSIC_PAGE_SIZE;
                    if ("random".equals(currentHomeTab)) {
                        renderHomeTabs("random");
                    }
                });
            }

            @Override
            public void onError(String message) {
                showHomeTabRefreshFailure("random", message);
            }
        });
    }

    private void openDeviceAudioPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, ADD_DEVICE_AUDIO_REQUEST);
    }

    private void addSelectedDeviceAudio(Intent data) {
        List<Uri> uris = new ArrayList<>();
        if (data.getData() != null) {
            uris.add(data.getData());
        }
        ClipData clipData = data.getClipData();
        if (clipData != null) {
            for (int i = 0; i < clipData.getItemCount(); i++) {
                Uri uri = clipData.getItemAt(i).getUri();
                if (uri != null && !uris.contains(uri)) {
                    uris.add(uri);
                }
            }
        }
        if (uris.isEmpty()) {
            return;
        }
        for (Uri uri : uris) {
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {
            }
        }
        String unknownSongLabel = tr("Unknown song");
        String unknownArtistLabel = tr("Unknown artist");
        new Thread(() -> {
            List<Song> selectedSongs = new ArrayList<>();
            for (Uri uri : uris) {
                String title = "";
                String artist = "";
                String album = "";
                try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                    if (cursor != null && cursor.moveToFirst()) {
                        int titleColumn = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE);
                        int displayNameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        int artistColumn = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST);
                        int albumColumn = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM);
                        if (titleColumn >= 0) {
                            title = cursor.getString(titleColumn);
                        }
                        if ((title == null || title.trim().isEmpty()) && displayNameColumn >= 0) {
                            title = cursor.getString(displayNameColumn);
                        }
                        if (artistColumn >= 0) {
                            artist = cursor.getString(artistColumn);
                        }
                        if (albumColumn >= 0) {
                            album = cursor.getString(albumColumn);
                        }
                    }
                } catch (Exception ignored) {
                }
                selectedSongs.add(new Song(
                        "device-uri:" + uri,
                        title == null || title.trim().isEmpty() ? unknownSongLabel : title,
                        artist == null || artist.trim().isEmpty() ? unknownArtistLabel : artist,
                        album == null ? "" : album,
                        "",
                        uri.toString()));
            }
            runOnUiThread(() -> {
                appendUniqueSongs(addedDeviceSongs, selectedSongs);
                persistAddedDeviceSongs();
                rebuildDeviceSongs();
                currentHomeTab = "device";
                renderHomeTabs("device");
            });
        }).start();
    }

    private void restoreAddedDeviceSongs() {
        try {
            JSONArray savedSongs = new JSONArray(appPrefs.getString(PREF_ADDED_DEVICE_SONGS, "[]"));
            for (int i = 0; i < savedSongs.length(); i++) {
                if (savedSongs.optJSONObject(i) != null) {
                    addedDeviceSongs.add(new Song(savedSongs.optJSONObject(i)));
                }
            }
        } catch (Exception ignored) {
            addedDeviceSongs.clear();
        }
        rebuildDeviceSongs();
    }

    private void persistAddedDeviceSongs() {
        JSONArray songs = new JSONArray();
        for (Song song : addedDeviceSongs) {
            songs.put(song.toJson());
        }
        appPrefs.edit().putString(PREF_ADDED_DEVICE_SONGS, songs.toString()).apply();
    }

    private void rebuildDeviceSongs() {
        deviceSongs.clear();
        appendUniqueSongs(deviceSongs, addedDeviceSongs);
        appendUniqueSongs(deviceSongs, scannedDeviceSongs);
    }

    private void loadDeviceSongs(boolean reset) {
        if (isTelevision()) {
            return;
        }
        currentHomeTab = "device";
        if (!hasAudioPermission()) {
            requestPermissions(new String[]{audioPermission()}, AUDIO_PERMISSION_REQUEST);
            return;
        }
        deviceScanStarted = true;
        if (deviceLoading) {
            return;
        }
        if (reset) {
            scannedDeviceSongs.clear();
            rebuildDeviceSongs();
            deviceNextOffset = 0;
            deviceHasMore = true;
            deviceRefreshFailed = false;
        }
        if (!deviceHasMore) {
            renderHomeTabs("device");
            return;
        }
        int offset = deviceNextOffset;
        String unknownSongLabel = tr("Unknown song");
        String unknownArtistLabel = tr("Unknown artist");
        String loadErrorLabel = tr("Can not load device music");
        deviceLoading = true;
        progressBar.setVisibility(View.VISIBLE);
        if (deviceSongs.isEmpty()) {
            showListLoading("Loading device music...");
        } else {
            renderHomeTabs("device", false);
        }
        new Thread(() -> {
            List<Song> songs = new ArrayList<>();
            boolean hasMore = false;
            try (Cursor cursor = getContentResolver().query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    new String[]{
                            MediaStore.Audio.Media._ID,
                            MediaStore.Audio.Media.TITLE,
                            MediaStore.Audio.Media.DISPLAY_NAME,
                            MediaStore.Audio.Media.ARTIST,
                            MediaStore.Audio.Media.ALBUM,
                            MediaStore.Audio.Media.ALBUM_ID
                    },
                    MediaStore.Audio.Media.IS_MUSIC + " != 0 AND " + MediaStore.Audio.Media.DURATION + " > 0",
                    null,
                    MediaStore.Audio.Media.DATE_ADDED + " DESC, " + MediaStore.Audio.Media._ID + " DESC")) {
                if (cursor != null) {
                    for (int skipped = 0; skipped < offset && cursor.moveToNext(); skipped++) {
                        // Move to the requested page without materializing earlier rows.
                    }
                    int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
                    int titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
                    int displayNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME);
                    int artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
                    int albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM);
                    int albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID);
                    while (cursor.moveToNext()) {
                        if (songs.size() == MUSIC_PAGE_SIZE) {
                            hasMore = true;
                            break;
                        }
                        long id = cursor.getLong(idColumn);
                        long albumId = cursor.getLong(albumIdColumn);
                        String title = cursor.getString(titleColumn);
                        if (title == null || title.trim().isEmpty()) {
                            title = cursor.getString(displayNameColumn);
                        }
                        String artist = cursor.getString(artistColumn);
                        String album = cursor.getString(albumColumn);
                        Uri contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
                        String artwork = albumId > 0
                                ? ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId).toString()
                                : "";
                        songs.add(new Song(
                                "device:" + id,
                                title == null ? unknownSongLabel : title,
                                artist == null || artist.trim().isEmpty() ? unknownArtistLabel : artist,
                                album == null ? "" : album,
                                artwork,
                                contentUri.toString()));
                    }
                }
                boolean pageHasMore = hasMore;
                runOnUiThread(() -> {
                    deviceLoading = false;
                    deviceRefreshFailed = false;
                    appendUniqueSongs(scannedDeviceSongs, songs);
                    rebuildDeviceSongs();
                    deviceNextOffset = offset + songs.size();
                    deviceHasMore = pageHasMore;
                    if ("device".equals(currentHomeTab)) {
                        renderHomeTabs("device", false);
                    }
                });
            } catch (Exception error) {
                runOnUiThread(() -> showHomeTabRefreshFailure(
                        "device",
                        error.getMessage() == null ? loadErrorLabel : error.getMessage()));
            }
        }).start();
    }

    private boolean hasAudioPermission() {
        return checkSelfPermission(audioPermission()) == PackageManager.PERMISSION_GRANTED;
    }

    private String audioPermission() {
        return Build.VERSION.SDK_INT >= 33
                ? Manifest.permission.READ_MEDIA_AUDIO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    private boolean isTelevision() {
        return getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK);
    }

    private void showHomeTabRefreshFailure(String tab, String message) {
        runOnUiThread(() -> {
            if ("device".equals(tab)) {
                deviceLoading = false;
                deviceRefreshFailed = true;
            } else if ("random".equals(tab)) {
                randomLoading = false;
                randomRefreshFailed = true;
            } else {
                homeLoading = false;
                homeRefreshFailed = true;
            }
            if (tab.equals(currentHomeTab)) {
                renderHomeTabs(tab);
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadNextHomeTabPage() {
        if (!showingHomeTabs || showingDetail) {
            return;
        }
        String tab = currentHomeTab;
        if ("device".equals(tab)) {
            if (!deviceScanStarted || deviceLoading || !deviceHasMore || deviceSongs.isEmpty()) {
                return;
            }
            loadDeviceSongs(false);
        } else if ("random".equals(tab)) {
            if (randomLoading || !randomHasMore || randomSongs.isEmpty()) {
                return;
            }
            randomLoading = true;
            progressBar.setVisibility(View.VISIBLE);
            renderHomeTabs(tab, false);
            repository.loadRandom(currentLang, randomListSeed, randomNextOffset, paginationCallback(tab));
        } else {
            if (homeLoading || !homeHasMore || homeSongs.isEmpty()) {
                return;
            }
            homeLoading = true;
            progressBar.setVisibility(View.VISIBLE);
            renderHomeTabs(tab, false);
            repository.loadHome(currentLang, homeNextOffset, false, paginationCallback(tab));
        }
    }

    private MusicRepository.Callback paginationCallback(String tab) {
        return new MusicRepository.Callback() {
            @Override
            public void onSongs(List<Song> songs) {
                runOnUiThread(() -> {
                    List<Song> target;
                    if ("random".equals(tab)) {
                        randomLoading = false;
                        randomHasMore = songs.size() == MUSIC_PAGE_SIZE;
                        randomNextOffset += MUSIC_PAGE_SIZE;
                        target = randomSongs;
                    } else {
                        homeLoading = false;
                        homeHasMore = songs.size() == MUSIC_PAGE_SIZE;
                        homeNextOffset += MUSIC_PAGE_SIZE;
                        target = homeSongs;
                    }
                    appendUniqueSongs(target, songs);
                    if (tab.equals(currentHomeTab) && showingHomeTabs) {
                        renderHomeTabs(tab, false);
                    }
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    if ("random".equals(tab)) {
                        randomLoading = false;
                    } else {
                        homeLoading = false;
                    }
                    progressBar.setVisibility(View.GONE);
                    if (tab.equals(currentHomeTab) && showingHomeTabs) {
                        renderHomeTabs(tab, false);
                        Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                });
            }
        };
    }

    private void appendUniqueSongs(List<Song> target, List<Song> songs) {
        for (Song song : songs) {
            boolean exists = false;
            for (Song current : target) {
                if (current.id.equals(song.id)
                        || (current.isLocal() && song.isLocal() && current.mp3.equals(song.mp3))) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                target.add(song);
            }
        }
    }

    void loadHomeFromMenu() {
        loadHome();
    }

    void purchaseRemoveAds() {
        monetizationManager.purchaseRemoveAds();
    }

    void loadMenuItems(String heading, String action, int fallbackIconRes) {
        loadMenuItems(heading, action, fallbackIconRes, false);
    }

    private void loadMenuItems(String heading, String action, int fallbackIconRes, boolean forceRefresh) {
        if ("artists".equals(action)) {
            setActiveBottomMenu("artists");
        } else if ("genres".equals(action)) {
            setActiveBottomMenu("genres");
        } else if ("tourism".equals(action)) {
            setActiveBottomMenu("travel");
        } else {
            setActiveBottomMenu("menu");
        }
        showingDetail = false;
        showingHomeTabs = false;
        detailBackToPlaylist = false;
        currentListHasHomeBack = true;
        detailPlayIcon = null;
        detailWaveView = null;
        detailSongId = "";
        progressBar.setVisibility(View.VISIBLE);
        showListLoading("Loading " + heading.toLowerCase(Locale.getDefault()) + "...");
        new MenuPager(heading, action, fallbackIconRes, forceRefresh).load();
    }

    private final class MenuPager implements MusicRepository.MenuItemCallback {
        final String heading, action, lang = currentLang;
        final int icon;
        final boolean refresh;
        final long seed = System.currentTimeMillis();
        final java.util.Set<String> seen = new java.util.HashSet<>();
        View anchor = songList.getChildAt(0);
        View footer;
        int offset;
        boolean loading;

        MenuPager(String heading, String action, int icon, boolean refresh) {
            this.heading = heading;
            this.action = action;
            this.icon = icon;
            this.refresh = refresh;
        }

        void load() {
            if (loading || anchor.getParent() != songList) return;
            loading = true;
            if (footer != null) songList.removeView(footer);
            if (offset > 0) {
                footer = loadingRow("Loading more...");
                songList.addView(footer);
            }
            repository.loadMenuItems(action, lang, refresh, offset, seed, this);
        }

        @Override
        public void onItems(List<MenuListItem> items, boolean hasMore) {
            runOnUiThread(() -> {
                if (anchor.getParent() != songList || isDestroyed()) return;
                loading = false;
                if (footer != null) songList.removeView(footer);
                footer = null;
                int received = items.size();
                if ("artists".equals(action) || "genres".equals(action)) {
                    items.removeIf(item -> !seen.add(item.id));
                }
                if (offset == 0) {
                    renderMenuItems(heading, action, items, icon);
                    anchor = songList.getChildAt(0);
                } else {
                    List<View> rows = new ArrayList<>();
                    for (MenuListItem item : items) rows.add(menuListItemRow(item, icon));
                    addResponsiveItems(rows);
                }
                offset += received;
                anchor.setTag(hasMore && !items.isEmpty() ? this : null);
            });
        }

        @Override
        public void onError(String message) {
            runOnUiThread(() -> {
                if (anchor.getParent() != songList || isDestroyed()) return;
                loading = false;
                showError(message);
                anchor.setTag(null);
                if (footer != null) songList.removeView(footer);
                if (offset == 0) {
                    songList.removeAllViews();
                    anchor = menuListTitleRow(heading, action, icon);
                    songList.addView(anchor);
                }
                footer = profileActionButton("Retry", CARD, ACCENT);
                footer.setOnClickListener(view -> load());
                songList.addView(footer, new LinearLayout.LayoutParams(-1, dp(48)));
            });
        }
    }

    private void loadSearch(String query) {
        setActiveBottomMenu("list");
        showingDetail = false;
        showingHomeTabs = false;
        detailBackToPlaylist = false;
        currentListHasHomeBack = false;
        progressBar.setVisibility(View.VISIBLE);
        setSearchLoading(true);
        showListLoading("Searching songs...");
        repository.search(query, currentLang, new MusicRepository.Callback() {
            @Override
            public void onSongs(List<Song> songs) {
                runOnUiThread(() -> {
                    setSearchLoading(false);
                    renderSearchResults(query, songs);
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    setSearchLoading(false);
                    showError(message);
                });
            }
        });
    }

    private void loadSongsByFilter(String heading, String action, String value) {
        if (value == null || value.trim().isEmpty()) {
            Toast.makeText(this, tr("No data available for this list."), Toast.LENGTH_SHORT).show();
            return;
        }
        showingDetail = false;
        showingHomeTabs = false;
        detailBackToPlaylist = false;
        currentListHasHomeBack = true;
        progressBar.setVisibility(View.VISIBLE);
        showListLoading("Loading " + heading.toLowerCase(Locale.getDefault()) + "...");
        repository.loadFilteredSongs(action, value, currentLang, new MusicRepository.Callback() {
            @Override
            public void onSongs(List<Song> songs) {
                runOnUiThread(() -> renderSongsWithBack(heading, songs, "List", () -> loadHome()));
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> showError(message));
            }
        });
    }

    private void showListLoading(String message) {
        detailPlayIcon = null;
        detailWaveView = null;
        songLoadingViews.clear();
        songList.removeAllViews();
        scrollToTop();
        songList.addView(loadingRow(message));
    }

    private View loadingRow(String message) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(14), dp(14), dp(14));
        row.setBackgroundColor(CARD);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(10));
        row.setLayoutParams(params);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.waiting);
        icon.setColorFilter(ACCENT);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        row.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));

        TextView text = bodyText(tr(message), 15, MUTED);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setPadding(dp(12), 0, 0, 0);
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }

    private void addResponsiveItems(List<View> items) {
        if (!isLandscapeLayout()) {
            for (View item : items) {
                songList.addView(item);
            }
            return;
        }
        for (int i = 0; i < items.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.TOP);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.setMargins(0, 0, 0, dp(10));
            songList.addView(row, rowParams);

            row.addView(items.get(i), twoColumnItemParams(false));
            if (i + 1 < items.size()) {
                row.addView(items.get(i + 1), twoColumnItemParams(true));
            } else {
                TextView spacer = new TextView(this);
                row.addView(spacer, twoColumnItemParams(true));
            }
        }
    }

    private LinearLayout.LayoutParams twoColumnItemParams(boolean right) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.setMargins(right ? dp(6) : 0, 0, right ? 0 : dp(6), 0);
        return params;
    }

    private boolean isLandscapeLayout() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    private void renderSongs(String heading, List<Song> songs) {
        progressBar.setVisibility(View.GONE);
        showingDetail = false;
        showingHomeTabs = false;
        detailBackToPlaylist = false;
        currentListHasHomeBack = false;
        detailPlayIcon = null;
        detailWaveView = null;
        detailSongId = "";
        lastHeading = heading;
        currentSongs.clear();
        currentSongs.addAll(songs);
        songList.removeAllViews();
        songLoadingViews.clear();
        scrollToTop();

        songList.addView(heading(heading));

        if (songs.isEmpty()) {
            TextView empty = bodyText(tr("No playable songs found."), 16, MUTED);
            empty.setPadding(dp(8), dp(28), dp(8), dp(28));
            songList.addView(empty);
            return;
        }

        List<View> rows = new ArrayList<>();
        for (int i = 0; i < songs.size(); i++) {
            rows.add(songRow(songs.get(i), i));
        }
        addResponsiveItems(rows);
    }

    private void renderSearchResults(String query, List<Song> songs) {
        renderSongsWithBack("Results: " + query, songs, "Main list", () -> loadHome());
    }

    private void renderSongsWithBack(String heading, List<Song> songs, String backLabel, Runnable backAction) {
        progressBar.setVisibility(View.GONE);
        showingDetail = false;
        showingHomeTabs = false;
        detailBackToPlaylist = false;
        currentListHasHomeBack = true;
        detailPlayIcon = null;
        detailWaveView = null;
        detailSongId = "";
        lastHeading = heading;
        currentSongs.clear();
        currentSongs.addAll(songs);
        songList.removeAllViews();
        songLoadingViews.clear();
        scrollToTop();

        LinearLayout back = backButton(backLabel);
        back.setOnClickListener(view -> backAction.run());
        songList.addView(back);
        songList.addView(heading(heading));

        if (songs.isEmpty()) {
            TextView empty = bodyText(tr("No playable songs found."), 16, MUTED);
            empty.setPadding(dp(8), dp(28), dp(8), dp(28));
            songList.addView(empty);
            return;
        }

        List<View> rows = new ArrayList<>();
        for (int i = 0; i < songs.size(); i++) {
            rows.add(songRow(songs.get(i), i));
        }
        addResponsiveItems(rows);
    }

    private void renderHomeTabs(String activeTab) {
        renderHomeTabs(activeTab, true);
    }

    private void renderHomeTabs(String activeTab, boolean resetScroll) {
        int previousScrollY = mainScrollView == null ? 0 : mainScrollView.getScrollY();
        progressBar.setVisibility(View.GONE);
        showingDetail = false;
        showingHomeTabs = true;
        detailBackToPlaylist = false;
        currentListHasHomeBack = false;
        detailPlayIcon = null;
        detailWaveView = null;
        detailSongId = "";
        currentHomeTab = activeTab == null || activeTab.isEmpty() ? "new" : activeTab;
        lastHeading = "device".equals(currentHomeTab)
                ? "On device"
                : ("random".equals(currentHomeTab) ? "Random" : "New songs");
        List<Song> songs = "device".equals(currentHomeTab)
                ? deviceSongs
                : ("random".equals(currentHomeTab) ? randomSongs : homeSongs);
        currentSongs.clear();
        currentSongs.addAll(songs);
        songList.removeAllViews();
        songLoadingViews.clear();
        if (resetScroll) {
            scrollToTop();
        }

        songList.addView(homeTabs());
        if ("device".equals(currentHomeTab)) {
            songList.addView(deviceActionButtons());
        }
        if (homeTabRefreshFailed(currentHomeTab)) {
            songList.addView(homeTabRefreshRow(currentHomeTab, !songs.isEmpty()));
        }

        if (songs.isEmpty()) {
            TextView empty = bodyText(tr("No playable songs found."), 16, MUTED);
            empty.setPadding(dp(8), dp(28), dp(8), dp(28));
            songList.addView(empty);
            return;
        }

        List<View> rows = new ArrayList<>();
        for (int i = 0; i < songs.size(); i++) {
            rows.add(songRow(songs.get(i), i));
        }
        addResponsiveItems(rows);
        boolean loadingMore = "device".equals(currentHomeTab)
                ? deviceLoading
                : ("random".equals(currentHomeTab) ? randomLoading : homeLoading);
        if (loadingMore) {
            songList.addView(loadingRow("Loading more songs..."));
        }
        if (!resetScroll && mainScrollView != null) {
            mainScrollView.post(() -> mainScrollView.scrollTo(0, previousScrollY));
        }
    }

    private LinearLayout homeTabs() {
        LinearLayout tabs = new LinearLayout(this);
        tabs.setGravity(Gravity.CENTER_VERTICAL);
        tabs.setPadding(0, 0, 0, dp(12));
        tabs.addView(homeTabButton("New songs", "new"), new LinearLayout.LayoutParams(0, dp(46), 1));
        LinearLayout.LayoutParams randomParams = new LinearLayout.LayoutParams(0, dp(46), 1);
        randomParams.setMargins(dp(8), 0, 0, 0);
        tabs.addView(homeTabButton("Random", "random"), randomParams);
        if (!isTelevision()) {
            LinearLayout.LayoutParams deviceParams = new LinearLayout.LayoutParams(0, dp(46), 1);
            deviceParams.setMargins(dp(8), 0, 0, 0);
            tabs.addView(homeTabButton("On device", "device"), deviceParams);
        }
        return tabs;
    }

    private LinearLayout deviceActionButtons() {
        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setPadding(0, 0, 0, dp(12));

        TextView addSongs = actionButton("Add songs");
        addSongs.setPadding(dp(16), 0, dp(16), 0);
        Drawable addSongsIcon = getDrawable(R.drawable.add_song);
        if (addSongsIcon != null) {
            addSongsIcon.setBounds(0, 0, dp(20), dp(20));
            addSongs.setCompoundDrawables(addSongsIcon, null, null, null);
            addSongs.setCompoundDrawablePadding(dp(8));
        }
        addSongs.setOnClickListener(view -> openDeviceAudioPicker());
        actions.addView(addSongs, new LinearLayout.LayoutParams(0, dp(44), 1));

        TextView scanDevice = actionButton("Scan device");
        scanDevice.setPadding(dp(16), 0, dp(16), 0);
        Drawable scanDeviceIcon = getDrawable(R.drawable.scanner);
        if (scanDeviceIcon != null) {
            scanDeviceIcon.setBounds(0, 0, dp(20), dp(20));
            scanDevice.setCompoundDrawables(scanDeviceIcon, null, null, null);
            scanDevice.setCompoundDrawablePadding(dp(8));
        }
        scanDevice.setEnabled(!deviceLoading);
        scanDevice.setAlpha(deviceLoading ? 0.55f : 1f);
        scanDevice.setOnClickListener(view -> loadDeviceSongs(true));
        LinearLayout.LayoutParams scanParams = new LinearLayout.LayoutParams(0, dp(44), 1);
        scanParams.setMargins(dp(8), 0, 0, 0);
        actions.addView(scanDevice, scanParams);
        return actions;
    }

    private TextView homeTabButton(String text, String tab) {
        boolean active = tab.equals(currentHomeTab);
        TextView button = bodyText(tr(text), 14, active ? Color.WHITE : ACCENT);
        button.setGravity(Gravity.CENTER);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setBackground(roundedTopDrawable(active ? ACCENT : Color.rgb(255, 240, 230)));
        button.setOnClickListener(view -> {
            if ("device".equals(tab)) {
                renderHomeTabs("device");
                return;
            }
            if ("random".equals(tab) && randomSongs.isEmpty()) {
                currentHomeTab = "random";
                loadRandomSongs();
                return;
            }
            renderHomeTabs(tab);
        });
        return button;
    }

    private boolean homeTabRefreshFailed(String tab) {
        if ("device".equals(tab)) {
            return deviceRefreshFailed;
        }
        if ("random".equals(tab)) {
            return randomRefreshFailed;
        }
        return homeRefreshFailed;
    }

    private View homeTabRefreshRow(String tab, boolean hasCachedSongs) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(12), dp(12));
        row.setBackgroundColor(CARD);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.setMargins(0, 0, 0, dp(12));
        row.setLayoutParams(rowParams);

        String warning = "device".equals(tab)
                ? "Can not load device music"
                : (hasCachedSongs ? "Update timed out. Showing saved songs." : "Loading timed out. Please try again.");
        TextView message = bodyText(tr(warning), 14, MUTED);
        message.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(message, new LinearLayout.LayoutParams(0, -2, 1));

        boolean loading = "device".equals(tab)
                ? deviceLoading
                : ("random".equals(tab) ? randomLoading : homeLoading);
        TextView refresh = actionButton("Refresh");
        Drawable refreshIcon = getDrawable(R.drawable.refresh);
        if (refreshIcon != null) {
            refreshIcon.setBounds(0, 0, dp(18), dp(18));
            refresh.setCompoundDrawables(refreshIcon, null, null, null);
            refresh.setCompoundDrawablePadding(dp(8));
        }
        refresh.setMinWidth(dp(104));
        refresh.setPadding(dp(14), 0, dp(14), 0);
        refresh.setEnabled(!loading);
        refresh.setAlpha(loading ? 0.55f : 1f);
        refresh.setOnClickListener(view -> {
            if ("device".equals(tab)) {
                loadDeviceSongs(true);
            } else if ("random".equals(tab)) {
                randomSongs.clear();
                loadRandomSongs();
            } else {
                loadHome(true);
            }
        });
        LinearLayout.LayoutParams refreshParams = new LinearLayout.LayoutParams(-2, dp(42));
        refreshParams.setMargins(dp(12), 0, 0, 0);
        row.addView(refresh, refreshParams);
        return row;
    }

    private GradientDrawable roundedTopDrawable(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        float radius = dp(12);
        drawable.setCornerRadii(new float[]{radius, radius, radius, radius, 0f, 0f, 0f, 0f});
        return drawable;
    }

    private void renderMenuItems(String heading, String action, List<MenuListItem> items, int fallbackIconRes) {
        progressBar.setVisibility(View.GONE);
        showingDetail = false;
        showingHomeTabs = false;
        detailBackToPlaylist = false;
        currentListHasHomeBack = false;
        lastHeading = heading;
        currentSongs.clear();
        songList.removeAllViews();
        songLoadingViews.clear();
        scrollToTop();
        songList.addView(menuListTitleRow(heading, action, fallbackIconRes));
        if (!items.isEmpty() && "tourism".equals(items.get(0).type)) {
            songList.addView(mapIntroRow());
        }

        if (items.isEmpty()) {
            TextView empty = bodyText(tr("No data yet."), 16, MUTED);
            empty.setPadding(dp(8), dp(28), dp(8), dp(28));
            songList.addView(empty);
            return;
        }

        List<View> rows = new ArrayList<>();
        for (MenuListItem item : items) {
            if ("memory".equals(item.type)) {
                rows.add(memoryTimelineRow(item, fallbackIconRes));
            } else if ("tourism".equals(item.type)) {
                rows.add(tourismMapRow(item, fallbackIconRes));
            } else {
                rows.add(menuListItemRow(item, fallbackIconRes));
            }
        }
        addResponsiveItems(rows);
    }

    private View menuListTitleRow(String titleText, String action, int fallbackIconRes) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.setMargins(0, 0, 0, dp(10));
        row.setLayoutParams(rowParams);

        TextView title = bodyText(tr(titleText), 22, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setPadding(dp(2), 0, dp(12), 0);
        row.addView(title, new LinearLayout.LayoutParams(0, dp(44), 1));

        ImageButton refresh = new ImageButton(this);
        refresh.setImageResource(R.drawable.refresh);
        refresh.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        refresh.setPadding(dp(10), dp(10), dp(10), dp(10));
        refresh.setBackgroundColor(ACCENT);
        refresh.setContentDescription(tr("Refresh") + " " + tr(titleText));
        refresh.setOnClickListener(view -> loadMenuItems(titleText, action, fallbackIconRes, true));
        row.addView(refresh, new LinearLayout.LayoutParams(dp(44), dp(44)));
        return row;
    }

    private View menuListItemRow(MenuListItem item, int fallbackIconRes) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(10), dp(10), dp(10));
        row.setBackgroundColor(CARD);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.setMargins(0, 0, 0, dp(10));
        row.setLayoutParams(rowParams);

        ImageView icon = new ImageView(this);
        icon.setBackgroundColor(Color.rgb(255, 226, 209));
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        row.addView(icon, new LinearLayout.LayoutParams(dp(58), dp(58)));
        if (item.avatar == null || item.avatar.isEmpty()) {
            icon.setImageResource(fallbackIconRes);
            icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            icon.setPadding(dp(10), dp(10), dp(10), dp(10));
        } else {
            imageLoader.load(item.avatar, icon);
        }

        LinearLayout textBox = new LinearLayout(this);
        textBox.setOrientation(LinearLayout.VERTICAL);
        textBox.setPadding(dp(12), 0, 0, 0);
        row.addView(textBox, new LinearLayout.LayoutParams(0, -2, 1));

        TextView title = bodyText(item.title, 17, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        textBox.addView(title);

        if (item.subtitle != null && !item.subtitle.isEmpty()) {
            TextView subtitle = bodyText(item.subtitle, 13, MUTED);
            subtitle.setPadding(0, dp(4), 0, 0);
            textBox.addView(subtitle);
        }
        attachMenuItemClick(row, item);
        return row;
    }

    private View memoryTimelineRow(MenuListItem item, int fallbackIconRes) {
        LinearLayout row = (LinearLayout) menuListItemRow(item, fallbackIconRes);
        row.setPadding(dp(8), dp(10), dp(10), dp(10));
        TextView year = bodyText(item.id, 13, Color.WHITE);
        year.setGravity(Gravity.CENTER);
        year.setTypeface(Typeface.DEFAULT_BOLD);
        year.setBackgroundColor(ACCENT);
        row.addView(year, 0, new LinearLayout.LayoutParams(dp(52), dp(52)));
        return row;
    }

    private View tourismMapRow(MenuListItem item, int fallbackIconRes) {
        LinearLayout row = (LinearLayout) menuListItemRow(item, fallbackIconRes);
        row.setBackgroundColor(Color.rgb(255, 240, 230));
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        return row;
    }

    private View mapIntroRow() {
        TextView map = bodyText(tr("World map · choose a country to hear music by region"), 15, Color.WHITE);
        map.setGravity(Gravity.CENTER);
        map.setTypeface(Typeface.DEFAULT_BOLD);
        map.setPadding(dp(14), 0, dp(14), 0);
        map.setBackgroundColor(Color.rgb(36, 17, 11));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(48));
        params.setMargins(0, 0, 0, dp(10));
        map.setLayoutParams(params);
        return map;
    }

    private void attachMenuItemClick(View row, MenuListItem item) {
        if ("artist".equals(item.type)) {
            row.setOnClickListener(view -> loadArtistDetail(item.id));
        } else if ("genre".equals(item.type)) {
            row.setOnClickListener(view -> loadGenreDetail(item));
        } else if ("memory".equals(item.type)) {
            row.setOnClickListener(view -> loadSongsByFilter(item.title, "year_songs", item.id));
        } else if ("tourism".equals(item.type)) {
            row.setOnClickListener(view -> loadSongsByFilter("Travel: " + item.title, "country_songs", item.id));
        } else if ("app".equals(item.type)) {
            Uri url = Uri.parse(item.url);
            if ("https".equals(url.getScheme()) && "carrot28.com".equalsIgnoreCase(url.getHost())) {
                StateListDrawable background = new StateListDrawable();
                background.addState(new int[]{android.R.attr.state_focused}, new ColorDrawable(Color.rgb(255, 226, 209)));
                background.addState(new int[0], new ColorDrawable(CARD));
                row.setBackground(background);
                row.setFocusable(true);
                row.setOnClickListener(view -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, url));
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(this, tr("No web browser is available."), Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }
    }

    private PlaylistManager selectedPlaylist() {
        if (cloudPlaylist != null) return cloudPlaylist.tracks;
        return categories.getOrDefault(localCategory, localPlaylist);
    }

    private View playlistSelector(int icon, String title, String value, boolean active, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(active ? DARK : CARD);
        row.setPadding(dp(12), dp(8), dp(12), dp(8));
        row.setMinimumHeight(dp(50));
        ImageView image = new ImageView(this);
        image.setImageResource(icon);
        image.setColorFilter(ACCENT);
        row.addView(image, new LinearLayout.LayoutParams(dp(24), dp(24)));
        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(dp(8), 0, dp(4), 0);
        labels.addView(bodyText(title, value.isEmpty() ? 15 : 12, active ? Color.WHITE : MUTED));
        if (!value.isEmpty()) {
            TextView name = bodyText(value, 16, active ? Color.WHITE : TEXT);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            labels.addView(name);
        }
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(bodyText("▾", 18, ACCENT));
        row.setOnClickListener(click);
        row.setFocusable(true);
        return row;
    }

    private void selectLocalCategory(Song toSave) {
        List<String> names = new ArrayList<>(categories.keySet());
        names.add(0, tr("All"));
        AlertDialog.Builder picker = new AlertDialog.Builder(this).setTitle(tr("Category Local"))
                .setSingleChoiceItems(names.toArray(new String[0]),
                        cloudPlaylist != null ? -1 : localCategory.isEmpty() ? 0 : names.indexOf(localCategory),
                        (dialog, index) -> {
                            dialog.dismiss();
                            String category = index == 0 ? "" : names.get(index);
                            if (toSave != null) {
                                saveLocalSong(toSave, category);
                            } else {
                                localCategory = category;
                                cloudPlaylist = null;
                                renderPlaylistScreen();
                            }
                        })
                .setNegativeButton(android.R.string.cancel, null);
        if (toSave != null) picker.setNeutralButton(tr("Add Category"), (d, w) -> categoryDialog(toSave, false));
        picker.show();
    }

    private void categoryDialog(Song initialSong, boolean rename) {
        CloudPlaylist cloud = rename ? cloudPlaylist : null;
        EditText input = profileInput(cloud == null ? "Category name" : "Playlist name", InputType.TYPE_CLASS_TEXT);
        input.setMinHeight(dp(48));
        if (rename) {
            input.setText(cloud == null ? localCategory : cloud.name);
            input.selectAll();
        }
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(rename ? tr("Rename") : tr("Add Category"))
                .setView(input).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                input.setError(cloud == null ? tr("Enter a category name.") : tr("Enter a playlist name."));
                return;
            }
            if (cloud != null) {
                dialog.dismiss();
                if (name.equals(cloud.name)) return;
                AlertDialog pending = new AlertDialog.Builder(this).setMessage(tr("Saving...")).setCancelable(false).show();
                repository.renameCloudPlaylist(cloud.id, name, sessionResult(pending, () -> selectCloudPlaylist(null), result -> {
                    cloud.name = name;
                    renderPlaylistScreen();
                }));
                return;
            }
            if ("All".equalsIgnoreCase(name) || tr("All").equalsIgnoreCase(name)
                    || categories.keySet().stream().anyMatch(key -> (!rename || !key.equals(localCategory))
                            && name.equalsIgnoreCase(key))) {
                input.setError(tr("This category already exists."));
                return;
            }
            if (rename) {
                Map<String, PlaylistManager> renamed = new LinkedHashMap<>();
                for (Map.Entry<String, PlaylistManager> entry : categories.entrySet()) {
                    renamed.put(entry.getKey().equals(localCategory) ? name : entry.getKey(), entry.getValue());
                }
                categories.clear();
                categories.putAll(renamed);
            } else {
                categories.put(name, new PlaylistManager());
            }
            dialog.dismiss();
            if (initialSong != null) {
                saveLocalSong(initialSong, name);
            } else {
                persistLocalPlaylist();
                localCategory = name;
                cloudPlaylist = null;
                renderPlaylistScreen();
            }
        });
    }

    private void confirmPlaylistDeletion() {
        CloudPlaylist cloud = cloudPlaylist;
        String category = localCategory;
        if (cloud == null && category.isEmpty()) return;
        new AlertDialog.Builder(this)
                .setTitle(cloud == null ? tr("Delete category?") : tr("Delete cloud playlist?"))
                .setMessage((cloud == null ? category : cloud.name) + "\n\n" + (cloud == null
                        ? tr("Songs will remain in All.") : tr("This playlist will be deleted from your account.")))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(tr("Delete"), (dialog, which) -> {
                    if (cloud == null) {
                        if (categories.remove(category) == playlistManager) {
                            stopAndHidePlayer();
                            playlistManager = localPlaylist;
                        }
                        localCategory = "";
                        persistLocalPlaylist();
                        renderPlaylistScreen();
                        return;
                    }
                    AlertDialog pending = new AlertDialog.Builder(this).setMessage(tr("Saving...")).setCancelable(false).show();
                    repository.deleteCloudPlaylist(cloud.id, sessionResult(pending, () -> selectCloudPlaylist(null), result -> {
                        if (playingCloudId == cloud.id) {
                            stopAndHidePlayer();
                            playlistManager = localPlaylist;
                        }
                        cloudPlaylist = null;
                        renderPlaylistScreen();
                    }));
                }).show();
    }

    private void movePlaylistSong(int first) {
        PlaylistManager selected = selectedPlaylist();
        if (first < 0 || first + 1 >= selected.playlistItems().size()) return;
        CloudPlaylist cloud = cloudPlaylist;
        int scrollY = mainScrollView.getScrollY();
        Runnable applyMove = () -> {
            selected.moveDown(first);
            if (cloud == null) {
                persistLocalPlaylist();
            } else if (playingCloudId == cloud.id && playlistManager != selected
                    && currentPlayingSong != null && selected.indexOf(currentPlayingSong.id) >= 0) {
                playlistManager = selected;
                selected.setCurrentIndex(selected.indexOf(currentPlayingSong.id));
            }
            if (playlistManager == selected) syncEditedQueue();
            renderPlaylistScreen();
            mainScrollView.post(() -> mainScrollView.scrollTo(0, scrollY));
        };
        if (cloud == null) {
            applyMove.run();
        } else if (accountLoggedIn) {
            AlertDialog pending = new AlertDialog.Builder(this).setMessage(tr("Saving...")).setCancelable(false).show();
            repository.moveCloudSong(cloud, first, sessionResult(pending, () -> selectCloudPlaylist(null), result -> applyMove.run()));
        }
    }

    private void confirmCloudSongRemoval(CloudPlaylist cloud, Song song) {
        new AlertDialog.Builder(this).setTitle(tr("Remove song from playlist?"))
                .setMessage(cloud.name + "\n" + song.name)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(tr("Remove"), (dialog, which) -> {
                    AlertDialog pending = new AlertDialog.Builder(this).setMessage(tr("Saving...")).setCancelable(false).show();
                    repository.removeCloudSong(cloud, song, sessionResult(pending, () -> selectCloudPlaylist(null), result -> {
                        cloud.tracks.removeAt(cloud.tracks.indexOf(song.id));
                        cloud.legacyPaths.remove(song.id);
                        if (playingCloudId == cloud.id) {
                            // Reopening the same playlist may have loaded a newer copy.
                            if (playlistManager != cloud.tracks) playlistManager.removeAt(playlistManager.indexOf(song.id));
                            syncEditedQueue();
                        }
                        renderPlaylistScreen();
                    }));
                }).show();
    }

    private void assignCategories(Song song) {
        if (categories.isEmpty()) {
            categoryDialog(song, false);
            return;
        }
        String[] names = categories.keySet().toArray(new String[0]);
        boolean[] checked = new boolean[names.length];
        for (int i = 0; i < names.length; i++) {
            checked[i] = categories.get(names[i]).indexOf(song.id) >= 0;
        }
        new AlertDialog.Builder(this).setTitle(tr("Category Local") + " · " + song.name)
                .setMultiChoiceItems(names, checked, (dialog, index, value) -> checked[index] = value)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    for (int i = 0; i < names.length; i++) {
                        PlaylistManager category = categories.get(names[i]);
                        if (checked[i]) category.add(song);
                        else category.removeAt(category.indexOf(song.id));
                    }
                    persistLocalPlaylist();
                    if (categories.containsValue(playlistManager)) syncEditedQueue();
                    if (!showingDetail && "Playlist".equals(lastHeading)) renderPlaylistScreen();
                }).show();
    }

    private MusicRepository.SessionCallback sessionResult(Dialog pending, Runnable retry, Consumer<JSONObject> success) {
        return (result, expired, error) -> runOnUiThread(() -> {
            if (!pending.isShowing() || isFinishing() || isDestroyed()) return;
            pending.dismiss();
            if (expired) {
                clearAccount();
                showProfileDialog(false, retry);
            } else if (result == null) {
                Toast.makeText(this, error.isEmpty() ? tr("Request failed. Please try again.") : error, Toast.LENGTH_LONG).show();
            } else {
                success.accept(result);
            }
        });
    }

    private void createCloudPlaylist(Song song) {
        EditText input = profileInput("Playlist name", InputType.TYPE_CLASS_TEXT);
        input.setMinHeight(dp(48));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(tr("New playlist")).setView(input)
                .setPositiveButton(android.R.string.ok, null).setNegativeButton(android.R.string.cancel, null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                input.setError(tr("Enter a playlist name."));
                return;
            }
            dialog.dismiss();
            AlertDialog pending = new AlertDialog.Builder(this).setMessage(tr("Saving...")).setCancelable(false).show();
            repository.createCloudPlaylist(name, sessionResult(pending, () -> selectCloudPlaylist(song), result -> {
                JSONObject item = result.optJSONObject("playlist");
                if (item != null) saveCloudSong(new CloudPlaylist(item), song);
                else Toast.makeText(this, tr("Request failed. Please try again."), Toast.LENGTH_LONG).show();
            }));
        });
    }

    private void saveCloudSong(CloudPlaylist target, Song song) {
        AlertDialog pending = new AlertDialog.Builder(this).setMessage(tr("Saving...")).setCancelable(false).show();
        repository.saveCloudSong(target.id, song, sessionResult(pending, () -> selectCloudPlaylist(song), result -> {
            if (cloudPlaylist != null && cloudPlaylist.id == target.id && cloudPlaylist.tracks.add(song)) {
                if (playlistManager == cloudPlaylist.tracks) syncEditedQueue();
                if (!showingDetail && "Playlist".equals(lastHeading)) renderPlaylistScreen();
            }
            Toast.makeText(this, result.optString("message", tr("Song saved to playlist.")), Toast.LENGTH_SHORT).show();
        }));
    }

    private void selectCloudPlaylist(Song toSave) {
        if (!accountLoggedIn) {
            showProfileDialog(false, () -> selectCloudPlaylist(toSave));
            return;
        }
        AlertDialog loading = new AlertDialog.Builder(this).setTitle(tr("Cloud Playlist"))
                .setMessage(tr("Loading cloud playlists..."))
                .setNegativeButton(android.R.string.cancel, null).show();
        repository.loadCloudPlaylists(new MusicRepository.CloudPlaylistCallback() {
            @Override
            public void onPlaylists(List<CloudPlaylist> playlists) {
                runOnUiThread(() -> {
                    if (!loading.isShowing() || isFinishing() || isDestroyed()) return;
                    loading.dismiss();
                    if (playlists.isEmpty() && toSave != null) {
                        createCloudPlaylist(toSave);
                        return;
                    }
                    if (playlists.isEmpty()) {
                        Toast.makeText(MainActivity.this, tr("No cloud playlists yet."), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String[] names = new String[playlists.size()];
                    int checked = -1;
                    for (int i = 0; i < names.length; i++) {
                        CloudPlaylist item = playlists.get(i);
                        names[i] = (item.name.isEmpty() ? tr("Playlist") : item.name) + " (" + item.songCount + ")";
                        if (cloudPlaylist != null && cloudPlaylist.id == item.id) checked = i;
                    }
                    AlertDialog.Builder picker = new AlertDialog.Builder(MainActivity.this).setTitle(tr("Cloud Playlist"))
                            .setSingleChoiceItems(names, checked, (dialog, index) -> {
                                dialog.dismiss();
                                if (toSave != null) {
                                    saveCloudSong(playlists.get(index), toSave);
                                } else {
                                    cloudPlaylist = playlists.get(index);
                                    renderPlaylistScreen();
                                }
                            }).setNegativeButton(android.R.string.cancel, null);
                    if (toSave != null) picker.setNeutralButton(tr("New playlist"), (d, w) -> createCloudPlaylist(toSave));
                    picker.show();
                });
            }

            @Override
            public void onSessionExpired() {
                runOnUiThread(() -> {
                    if (!loading.isShowing() || isFinishing() || isDestroyed()) return;
                    loading.dismiss();
                    clearAccount();
                    showProfileDialog(false, () -> selectCloudPlaylist(toSave));
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    if (!loading.isShowing() || isFinishing() || isDestroyed()) return;
                    loading.dismiss();
                    Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void renderPlaylistScreen() {
        setActiveBottomMenu("playlist");
        progressBar.setVisibility(View.GONE);
        showingDetail = false;
        showingHomeTabs = false;
        detailBackToPlaylist = false;
        currentListHasHomeBack = false;
        detailPlayIcon = null;
        detailWaveView = null;
        detailSongId = "";
        lastHeading = "Playlist";
        currentSongs.clear();
        currentSongs.addAll(selectedPlaylist().playlistItems());
        songList.removeAllViews();
        songLoadingViews.clear();
        scrollToTop();

        LinearLayout back = backButton("Music List");
        back.setOnClickListener(view -> loadHome());
        songList.addView(back);
        songList.addView(heading(tr("Playlist")));
        LinearLayout local = new LinearLayout(this);
        local.setGravity(Gravity.CENTER_VERTICAL);
        local.setPadding(0, 0, 0, dp(8));
        local.addView(playlistSelector(R.drawable.category, tr("Category Local"),
                localCategory.isEmpty() ? tr("All") : localCategory, cloudPlaylist == null,
                view -> selectLocalCategory(null)), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout add = iconActionButton("Add Category", R.drawable.add_category);
        add.setOnClickListener(view -> categoryDialog(null, false));
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(-2, -1);
        addParams.setMargins(dp(8), 0, 0, 0);
        local.addView(add, addParams);
        songList.addView(local);
        LinearLayout.LayoutParams cloudParams = new LinearLayout.LayoutParams(-1, -2);
        cloudParams.setMargins(0, 0, 0, dp(14));
        songList.addView(playlistSelector(R.drawable.cloud_playlist, tr("Cloud Playlist"),
                cloudPlaylist == null ? "" : cloudPlaylist.name, cloudPlaylist != null,
                view -> selectCloudPlaylist(null)), cloudParams);

        if (cloudPlaylist == null ? !localCategory.isEmpty() : accountLoggedIn) {
            LinearLayout controls = new LinearLayout(this);
            controls.setPadding(0, 0, 0, dp(14));
            TextView rename = profileActionButton("Rename", CARD, TEXT);
            rename.setOnClickListener(view -> categoryDialog(null, true));
            controls.addView(rename, new LinearLayout.LayoutParams(0, dp(46), 1));
            TextView delete = profileActionButton("Delete", CARD, Color.rgb(179, 39, 32));
            delete.setOnClickListener(view -> confirmPlaylistDeletion());
            LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(0, dp(46), 1);
            deleteParams.setMargins(dp(8), 0, 0, 0);
            controls.addView(delete, deleteParams);
            songList.addView(controls);
        }

        if (currentSongs.isEmpty()) {
            TextView empty = bodyText(tr("No songs in this playlist yet."), 16, MUTED);
            empty.setPadding(dp(8), dp(28), dp(8), dp(28));
            songList.addView(empty);
            return;
        }

        List<View> rows = new ArrayList<>();
        for (int i = 0; i < currentSongs.size(); i++) {
            rows.add(playlistRow(currentSongs.get(i), i));
        }
        addResponsiveItems(rows);
    }

    private void loadArtistDetail(String artistId) {
        if (artistId == null || artistId.trim().isEmpty()) {
            Toast.makeText(this, tr("Artist information is not available."), Toast.LENGTH_SHORT).show();
            return;
        }
        progressBar.setVisibility(View.VISIBLE);
        showListLoading("Loading artist...");
        repository.loadArtist(artistId, new MusicRepository.ArtistCallback() {
            @Override
            public void onArtist(Artist artist, List<Song> songs) {
                runOnUiThread(() -> renderArtistDetail(artist, songs));
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> showError(message));
            }
        });
    }

    private void renderArtistDetail(Artist artist, List<Song> songs) {
        progressBar.setVisibility(View.GONE);
        showingDetail = true;
        showingHomeTabs = false;
        detailBackToPlaylist = false;
        currentListHasHomeBack = false;
        detailPlayIcon = null;
        detailWaveView = null;
        detailSongId = "";
        currentArtistDetail = artist;
        currentGenreDetail = null;
        lastHeading = "Artists";
        currentSongs.clear();
        currentSongs.addAll(songs);
        songList.removeAllViews();
        songLoadingViews.clear();
        scrollToTop();

        LinearLayout back = backButton("List");
        back.setOnClickListener(view -> loadMenuItems("Artists", "artists", R.drawable.singer));
        songList.addView(back);

        TagFlowLayout tags = new TagFlowLayout(this, dp(8), dp(8));
        tags.setPadding(0, dp(4), 0, dp(8));
        addTag(tags, "Songs", artist.songCount > 0 ? String.valueOf(artist.songCount) : String.valueOf(songs.size()));
        addTag(tags, "Language", artist.lang);
        addCatalogDetailHeader(
                artist.avatar,
                artist.name.isEmpty() ? tr("Artists") : artist.name,
                tags,
                view -> shareText(artist.name, artist.url)
        );

        if (!artist.description.isEmpty()) {
            songList.addView(sectionTitle("Description"));
            TextView description = bodyText(artist.description.replace("\\n", "\n"), 15, MUTED);
            description.setLineSpacing(dp(3), 1.0f);
            songList.addView(description);
        }

        songList.addView(sectionTitle("Artist songs"));
        if (songs.isEmpty()) {
            TextView empty = bodyText(tr("This artist has no songs yet."), 16, MUTED);
            empty.setPadding(dp(8), dp(18), dp(8), dp(24));
            songList.addView(empty);
            return;
        }
        for (int i = 0; i < songs.size(); i++) {
            songList.addView(songRow(songs.get(i), i));
        }
    }

    private void loadGenreDetail(MenuListItem genre) {
        if (genre == null || genre.id.trim().isEmpty()) {
            Toast.makeText(this, tr("No data available for this list."), Toast.LENGTH_SHORT).show();
            return;
        }
        showingDetail = false;
        showingHomeTabs = false;
        detailBackToPlaylist = false;
        currentListHasHomeBack = true;
        progressBar.setVisibility(View.VISIBLE);
        showListLoading("Loading genre...");
        repository.loadFilteredSongs("genre_songs", genre.id, currentLang, new MusicRepository.Callback() {
            @Override
            public void onSongs(List<Song> songs) {
                runOnUiThread(() -> renderGenreDetail(genre, songs));
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> showError(message));
            }
        });
    }

    private void renderGenreDetail(MenuListItem genre, List<Song> songs) {
        progressBar.setVisibility(View.GONE);
        showingDetail = true;
        showingHomeTabs = false;
        detailBackToPlaylist = false;
        currentListHasHomeBack = false;
        detailPlayIcon = null;
        detailWaveView = null;
        detailSongId = "";
        currentArtistDetail = null;
        currentGenreDetail = genre;
        lastHeading = "Genres";
        currentSongs.clear();
        currentSongs.addAll(songs);
        songList.removeAllViews();
        songLoadingViews.clear();
        scrollToTop();

        LinearLayout back = backButton("List");
        back.setOnClickListener(view -> loadMenuItems("Genres", "genres", R.drawable.genre));
        songList.addView(back);

        TagFlowLayout tags = new TagFlowLayout(this, dp(8), dp(8));
        tags.setPadding(0, dp(4), 0, dp(8));
        addTag(tags, "Genre", genre.id);
        addTag(tags, "Songs", String.valueOf(genre.songCount > 0 ? genre.songCount : songs.size()));
        addCatalogDetailHeader(genre.avatar, genre.title, tags, view -> shareText(genre.title, genre.url));

        if (!genre.description.isEmpty()) {
            songList.addView(sectionTitle("Description"));
            TextView description = bodyText(genre.description.replace("\\n", "\n"), 15, MUTED);
            description.setLineSpacing(dp(3), 1.0f);
            songList.addView(description);
        }

        songList.addView(sectionTitle("Genre songs"));
        if (songs.isEmpty()) {
            TextView empty = bodyText(tr("No playable songs found."), 16, MUTED);
            empty.setPadding(dp(8), dp(18), dp(8), dp(24));
            songList.addView(empty);
            return;
        }
        for (int i = 0; i < songs.size(); i++) {
            songList.addView(songRow(songs.get(i), i));
        }
    }

    private void addCatalogDetailHeader(String avatarUrl, String title, TagFlowLayout tags, View.OnClickListener shareListener) {
        ImageView avatar = new ImageView(this);
        avatar.setBackgroundColor(Color.rgb(255, 226, 209));
        avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);

        LinearLayout detailColumn = new LinearLayout(this);
        detailColumn.setOrientation(LinearLayout.VERTICAL);
        detailColumn.addView(heading(title));
        detailColumn.addView(tags);

        LinearLayout share = iconActionButton("Share", R.drawable.share);
        share.setOnClickListener(shareListener);
        LinearLayout.LayoutParams shareParams = new LinearLayout.LayoutParams(-1, dp(48));
        shareParams.setMargins(0, dp(8), 0, 0);
        detailColumn.addView(share, shareParams);

        if (isLandscapeLayout()) {
            LinearLayout headerRow = new LinearLayout(this);
            headerRow.setOrientation(LinearLayout.HORIZONTAL);
            headerRow.setGravity(Gravity.TOP);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.setMargins(0, 0, 0, dp(16));
            songList.addView(headerRow, rowParams);

            LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(0, dp(300), 1);
            avatarParams.setMargins(0, 0, dp(18), 0);
            headerRow.addView(avatar, avatarParams);
            headerRow.addView(detailColumn, new LinearLayout.LayoutParams(0, -2, 1));
        } else {
            LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(-1, dp(300));
            avatarParams.setMargins(0, 0, 0, dp(16));
            songList.addView(avatar, avatarParams);
            songList.addView(detailColumn);
        }
        imageLoader.load(avatarUrl, avatar);
    }

    private View playlistRow(Song song, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(10), dp(10), dp(10));
        row.setBackgroundColor(CARD);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.setMargins(0, 0, 0, dp(10));
        row.setLayoutParams(rowParams);

        ImageView cover = new ImageView(this);
        cover.setBackgroundColor(Color.rgb(255, 226, 209));
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        row.addView(cover, new LinearLayout.LayoutParams(dp(58), dp(58)));
        imageLoader.load(song.avatar, cover);

        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.VERTICAL);
        meta.setPadding(dp(12), 0, dp(8), 0);
        row.addView(meta, new LinearLayout.LayoutParams(0, -2, 1));

        TextView name = bodyText(song.name, 16, TEXT);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        meta.addView(name);

        TextView artist = bodyText(song.artist.isEmpty() ? "Heart Beat Play" : song.artist, 12, MUTED);
        artist.setPadding(0, dp(4), 0, dp(6));
        meta.addView(artist);

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        meta.addView(actions);

        PlaylistManager selected = selectedPlaylist();
        if (cloudPlaylist == null || accountLoggedIn) {
            ImageButton up = smallIconButton(R.drawable.up_arrow, view -> movePlaylistSong(index - 1));
            ImageButton down = smallIconButton(R.drawable.down_arrow, view -> movePlaylistSong(index));
            up.setContentDescription(tr("Move up"));
            down.setContentDescription(tr("Move down"));
            up.setEnabled(index > 0);
            down.setEnabled(index + 1 < currentSongs.size());
            up.setAlpha(up.isEnabled() ? 1f : 0.35f);
            down.setAlpha(down.isEnabled() ? 1f : 0.35f);
            actions.addView(up);
            actions.addView(down);
        }
        if (cloudPlaylist == null) {
            ImageButton assign = smallIconButton(R.drawable.category, view -> assignCategories(song));
            assign.setContentDescription(tr("Category Local"));
            actions.addView(assign);
            actions.addView(smallIconButton(R.drawable.delete, view -> {
                boolean affectsQueue = selected == playlistManager || (selected == localPlaylist
                        && categories.containsValue(playlistManager) && playlistManager.indexOf(song.id) >= 0);
                if (selected.removeAt(index)) {
                    if (selected == localPlaylist) {
                        for (PlaylistManager category : categories.values()) {
                            category.removeAt(category.indexOf(song.id));
                        }
                        removeOfflineSong(song);
                    }
                    persistLocalPlaylist();
                    if (affectsQueue) syncEditedQueue();
                }
                updatePlaylistButtons();
                renderPlaylistScreen();
            }));
        } else if (accountLoggedIn) {
            CloudPlaylist cloud = cloudPlaylist;
            ImageButton remove = smallIconButton(R.drawable.delete, view -> confirmCloudSongRemoval(cloud, song));
            remove.setContentDescription(tr("Remove song from playlist?") + " " + song.name);
            actions.addView(remove);
        }
        actions.addView(smallIconButton(R.drawable.info, view -> {
            detailBackToPlaylist = true;
            showSongDetail(song, index);
        }));
        row.setOnClickListener(view -> playAt(index, selected));
        return row;
    }

    private View songRow(Song song, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(10), dp(10), dp(10));
        row.setBackgroundColor(CARD);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.setMargins(0, 0, 0, dp(10));
        row.setLayoutParams(rowParams);

        FrameLayout coverFrame = new FrameLayout(this);
        row.addView(coverFrame, new LinearLayout.LayoutParams(dp(72), dp(72)));

        ImageView cover = new ImageView(this);
        cover.setBackgroundColor(Color.rgb(255, 226, 209));
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        coverFrame.addView(cover, new FrameLayout.LayoutParams(-1, -1));
        imageLoader.load(song.avatar, cover);

        ImageView loading = new ImageView(this);
        loading.setImageResource(R.drawable.waiting);
        loading.setColorFilter(Color.WHITE);
        loading.setBackgroundColor(Color.argb(122, 16, 11, 9));
        loading.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        loading.setPadding(dp(18), dp(18), dp(18), dp(18));
        loading.setVisibility(isSongLoading(song.id) ? View.VISIBLE : View.GONE);
        coverFrame.addView(loading, new FrameLayout.LayoutParams(-1, -1));
        registerSongLoadingView(song.id, loading);

        coverFrame.setOnClickListener(view -> {
            detailBackToPlaylist = false;
            showSongDetail(song, index);
        });

        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.VERTICAL);
        meta.setPadding(dp(12), 0, dp(8), 0);
        row.addView(meta, new LinearLayout.LayoutParams(0, -2, 1));

        TextView name = bodyText(song.name, 17, TEXT);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        meta.addView(name);

        TextView artist = bodyText(song.artist.isEmpty() ? "Heart Beat Play" : song.artist, 13, MUTED);
        artist.setPadding(0, dp(4), 0, 0);
        meta.addView(artist);

        ImageButton addPlaylist = new ImageButton(this);
        addPlaylist.setImageResource(R.drawable.add_to_playlist);
        addPlaylist.setColorFilter(Color.WHITE);
        addPlaylist.setBackgroundColor(Color.rgb(36, 17, 11));
        addPlaylist.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        addPlaylist.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(dp(46), dp(46));
        addParams.setMargins(0, 0, dp(8), 0);
        row.addView(addPlaylist, addParams);
        addPlaylist.setOnClickListener(view -> addToPlaylist(song));

        ImageButton play = new ImageButton(this);
        play.setImageResource(android.R.drawable.ic_media_play);
        play.setColorFilter(Color.WHITE);
        play.setBackgroundColor(ACCENT);
        row.addView(play, new LinearLayout.LayoutParams(dp(46), dp(46)));
        play.setOnClickListener(view -> playAt(index));
        row.setOnClickListener(view -> playAt(index));
        return row;
    }

    private void registerSongLoadingView(String songId, ImageView view) {
        if (songId == null || songId.isEmpty()) {
            return;
        }
        List<ImageView> views = songLoadingViews.get(songId);
        if (views == null) {
            views = new ArrayList<>();
            songLoadingViews.put(songId, views);
        }
        views.add(view);
    }

    private void setLoadingSong(String songId) {
        loadingSongId = songId == null ? "" : songId;
        refreshSongLoadingViews();
    }

    private boolean isSongLoading(String songId) {
        return songId != null && (songId.equals(loadingSongId) || songId.equals(pendingSongDetailId));
    }

    private void refreshSongLoadingViews() {
        for (Map.Entry<String, List<ImageView>> entry : songLoadingViews.entrySet()) {
            int visibility = isSongLoading(entry.getKey()) ? View.VISIBLE : View.GONE;
            for (ImageView view : entry.getValue()) {
                view.setVisibility(visibility);
            }
        }
    }

    private void showSongDetail(Song song, int index) {
        if (song.isLocal()) {
            renderSongDetail(song, index);
            return;
        }
        Song cached = songDetails.get(song.id);
        if (cached != null) {
            renderSongDetail(cached, index);
            return;
        }
        if (song.id.equals(pendingSongDetailId)) {
            return;
        }
        pendingSongDetailId = song.id;
        refreshSongLoadingViews();
        progressBar.setVisibility(View.VISIBLE);
        repository.loadSong(song.id, new MusicRepository.SongCallback() {
            @Override
            public void onSong(Song detailedSong) {
                runOnUiThread(() -> {
                    songDetails.put(detailedSong.id, detailedSong);
                    if (!detailedSong.id.equals(pendingSongDetailId)) {
                        return;
                    }
                    pendingSongDetailId = "";
                    refreshSongLoadingViews();
                    progressBar.setVisibility(View.GONE);
                    int currentIndex = findSongIndex(detailedSong.id);
                    if (currentIndex >= 0) {
                        currentSongs.set(currentIndex, detailedSong);
                    } else {
                        currentIndex = index;
                    }
                    renderSongDetail(detailedSong, currentIndex);
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    if (!song.id.equals(pendingSongDetailId)) {
                        return;
                    }
                    pendingSongDetailId = "";
                    refreshSongLoadingViews();
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void renderSongDetail(Song song, int index) {
        showingDetail = true;
        currentArtistDetail = null;
        currentGenreDetail = null;
        progressBar.setVisibility(View.GONE);
        songList.removeAllViews();
        scrollToTop();

        LinearLayout back = backButton(lastHeading);
        back.setOnClickListener(view -> {
            if (detailBackToPlaylist) {
                renderPlaylistScreen();
            } else if (showingHomeTabs) {
                renderHomeTabs(currentHomeTab);
            } else if (currentListHasHomeBack) {
                renderSongsWithBack(lastHeading, new ArrayList<>(currentSongs), "List", () -> loadHome());
            } else {
                renderSongs(lastHeading, new ArrayList<>(currentSongs));
            }
        });
        songList.addView(back);

        boolean landscape = isLandscapeLayout();
        FrameLayout coverFrame = new FrameLayout(this);
        LinearLayout detailColumn;
        if (landscape) {
            LinearLayout detailRow = new LinearLayout(this);
            detailRow.setOrientation(LinearLayout.HORIZONTAL);
            detailRow.setGravity(Gravity.TOP);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.setMargins(0, 0, 0, dp(16));
            songList.addView(detailRow, rowParams);

            LinearLayout.LayoutParams coverParams = new LinearLayout.LayoutParams(0, dp(320), 1);
            coverParams.setMargins(0, 0, dp(18), 0);
            detailRow.addView(coverFrame, coverParams);

            detailColumn = new LinearLayout(this);
            detailColumn.setOrientation(LinearLayout.VERTICAL);
            detailRow.addView(detailColumn, new LinearLayout.LayoutParams(0, -2, 1));
        } else {
            LinearLayout.LayoutParams coverParams = new LinearLayout.LayoutParams(-1, dp(320));
            coverParams.setMargins(0, 0, 0, dp(16));
            songList.addView(coverFrame, coverParams);
            detailColumn = songList;
        }

        ImageView cover = new ImageView(this);
        cover.setBackgroundColor(Color.rgb(255, 226, 209));
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        coverFrame.addView(cover, new FrameLayout.LayoutParams(-1, -1));
        imageLoader.load(song.avatar, cover);

        detailWaveView = new AudioWaveView(this);
        detailWaveView.setBackgroundColor(Color.argb(92, 16, 11, 9));
        detailWaveView.setVisibility(View.GONE);
        FrameLayout.LayoutParams waveParams = new FrameLayout.LayoutParams(dp(96), dp(58), Gravity.BOTTOM | Gravity.END);
        waveParams.setMargins(0, 0, dp(14), dp(14));
        coverFrame.addView(detailWaveView, waveParams);

        detailColumn.addView(heading(song.name));
        detailColumn.addView(songTagFlow(song));

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setPadding(0, dp(12), 0, dp(16));
        detailColumn.addView(actions, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout play = iconActionButton("Play song", R.drawable.play);
        detailPlayIcon = (ImageView) play.getChildAt(0);
        detailSongId = song.id;
        updateDetailPlayIcon();
        actions.addView(play, new LinearLayout.LayoutParams(0, dp(48), 1));
        play.setOnClickListener(view -> playOrToggleAt(index));

        LinearLayout addPlaylist = iconActionButton("Playlist", R.drawable.add_to_playlist);
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(0, dp(48), 1);
        addParams.setMargins(dp(10), 0, 0, 0);
        actions.addView(addPlaylist, addParams);
        addPlaylist.setOnClickListener(view -> addToPlaylist(song));

        LinearLayout share = iconActionButton("Share", R.drawable.share);
        LinearLayout.LayoutParams shareParams = new LinearLayout.LayoutParams(0, dp(48), 1);
        shareParams.setMargins(dp(10), 0, 0, 0);
        actions.addView(share, shareParams);
        share.setOnClickListener(view -> shareSong(song));

        if (!song.isLocal()) {
            LinearLayout export = iconActionButton("Export MP3", android.R.drawable.stat_sys_download_done);
            LinearLayout.LayoutParams exportParams = new LinearLayout.LayoutParams(-1, dp(48));
            exportParams.setMargins(0, 0, 0, landscape ? 0 : dp(16));
            detailColumn.addView(export, exportParams);
            export.setOnClickListener(view -> monetizationManager.runAfterRewarded(() -> startMp3Export(song)));
        }

        if (!song.lyrics.trim().isEmpty()) {
            songList.addView(sectionTitle("Lyrics"));
            TextView lyrics = bodyText(song.lyrics.replace("\\n", "\n"), 15, TEXT);
            lyrics.setLineSpacing(dp(3), 1.0f);
            lyrics.setPadding(0, dp(8), 0, dp(24));
            songList.addView(lyrics);
        }
    }

    private View metaLine(String label, String value) {
        if (value == null || value.trim().isEmpty()) {
            TextView spacer = new TextView(this);
            spacer.setVisibility(View.GONE);
            return spacer;
        }
        TextView text = bodyText(label + ": " + value, 14, MUTED);
        text.setPadding(0, dp(5), 0, 0);
        return text;
    }

    private TagFlowLayout songTagFlow(Song song) {
        TagFlowLayout tags = new TagFlowLayout(this, dp(8), dp(8));
        tags.setPadding(0, dp(4), 0, dp(8));
        String[] artistNames = (song.artist.isEmpty() ? "Heart Beat Play" : song.artist).split("\\s*,\\s*");
        String[] artistIds = (song.artistIds.isEmpty() ? song.artistId : song.artistIds).split("\\s*,\\s*");
        for (int i = 0; i < artistNames.length; i++) {
            String artistName = artistNames[i].trim();
            String artistId = i < artistIds.length ? artistIds[i].trim() : "";
            addTag(tags, "Artist", artistName, R.drawable.singer, view -> {
                if (artistId.isEmpty()) {
                    Toast.makeText(this, tr("Artist information is not available."), Toast.LENGTH_SHORT).show();
                    return;
                }
                loadArtistDetail(artistId);
            });
        }
        addTag(tags, "Album", song.album);
        addTag(tags, "Genre", song.genre, R.drawable.genre, view -> loadSongsByFilter("Genre: " + song.genre, "genre_songs", firstCsvValue(song.genre)));
        addTag(tags, "Year", song.year, R.drawable.memory, view -> loadSongsByFilter("Music from " + song.year, "year_songs", song.year));
        addTag(tags, "Language", song.country.isEmpty() ? song.lang : song.country + " · " + song.lang.toUpperCase());
        addTag(tags, "Plays", song.viewCount > 0 ? String.valueOf(song.viewCount) : "");
        return tags;
    }

    private void addTag(TagFlowLayout tags, String label, String value) {
        addTag(tags, label, value, 0, null);
    }

    private void addTag(TagFlowLayout tags, String label, String value, View.OnClickListener listener) {
        addTag(tags, label, value, 0, listener);
    }

    private void addTag(TagFlowLayout tags, String label, String value, int iconRes, View.OnClickListener listener) {
        if (value == null || value.trim().isEmpty()) {
            return;
        }
        int tagColor = Color.rgb(138, 31, 17);
        TextView tag = bodyText(tr(label) + ": " + value, 13, tagColor);
        tag.setTypeface(Typeface.DEFAULT_BOLD);
        tag.setPadding(dp(10), 0, dp(10), 0);
        tag.setGravity(Gravity.CENTER);
        tag.setBackgroundColor(Color.rgb(255, 240, 230));
        if (iconRes != 0) {
            Drawable icon = getResources().getDrawable(iconRes).mutate();
            icon.setTint(tagColor);
            int iconSize = dp(14);
            icon.setBounds(0, 0, iconSize, iconSize);
            tag.setCompoundDrawables(icon, null, null, null);
            tag.setCompoundDrawablePadding(dp(5));
        }
        if (listener != null) {
            tag.setOnClickListener(listener);
        }
        tags.addView(tag, new LinearLayout.LayoutParams(-2, dp(34)));
    }

    private String firstCsvValue(String value) {
        if (value == null) {
            return "";
        }
        String[] parts = value.split(",");
        return parts.length == 0 ? value.trim() : parts[0].trim();
    }

    private LinearLayout backButton(String label) {
        LinearLayout button = new LinearLayout(this);
        button.setGravity(Gravity.CENTER_VERTICAL);
        button.setPadding(dp(12), 0, dp(14), 0);
        button.setBackgroundColor(Color.rgb(255, 240, 230));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(44));
        params.setMargins(0, 0, 0, dp(12));
        button.setLayoutParams(params);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.back);
        icon.setColorFilter(ACCENT);
        button.addView(icon, new LinearLayout.LayoutParams(dp(22), dp(22)));

        TextView text = bodyText(label, 15, ACCENT);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setPadding(dp(8), 0, 0, 0);
        button.addView(text);
        return button;
    }

    private TextView heading(String text) {
        TextView view = bodyText(text, 22, TEXT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setPadding(dp(2), 0, 0, dp(10));
        return view;
    }

    private TextView sectionTitle(String text) {
        TextView view = bodyText(tr(text), 18, TEXT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setPadding(0, dp(18), 0, dp(4));
        return view;
    }

    private TextView actionButton(String text) {
        TextView view = bodyText(tr(text), 15, Color.WHITE);
        view.setGravity(Gravity.CENTER);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setBackgroundColor(ACCENT);
        return view;
    }

    private LinearLayout iconActionButton(String text, int iconRes) {
        LinearLayout button = new LinearLayout(this);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(12), 0, dp(12), 0);
        button.setBackgroundColor(ACCENT);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(Color.WHITE);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.addView(icon, new LinearLayout.LayoutParams(dp(18), dp(18)));

        TextView label = bodyText(tr(text), 15, Color.WHITE);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(dp(8), 0, 0, 0);
        button.addView(label);
        return button;
    }

    private ImageButton smallIconButton(int iconRes, View.OnClickListener listener) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(iconRes);
        button.setColorFilter(Color.WHITE);
        button.setBackgroundColor(Color.rgb(36, 17, 11));
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(7), dp(7), dp(7), dp(7));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(34), dp(34));
        params.setMargins(0, 0, dp(6), 0);
        button.setLayoutParams(params);
        button.setOnClickListener(listener);
        return button;
    }

    private TextView bodyText(String text, int size, int color) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private void showLoopModeDialog() {
        Dialog dialog = new Dialog(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(18), dp(18), dp(18));
        GradientDrawable panelBackground = new GradientDrawable();
        panelBackground.setColor(Color.WHITE);
        panelBackground.setCornerRadii(new float[]{dp(22), dp(22), dp(22), dp(22), 0, 0, 0, 0});
        panel.setBackground(panelBackground);

        TextView title = bodyText(tr("Loop Mode"), 21, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(4), 0, 0, dp(12));
        panel.addView(title);

        int[] modes = new int[]{LOOP_MODE_OFF, LOOP_MODE_ALL, LOOP_MODE_ONE, LOOP_MODE_SHUFFLE};
        int[] icons = new int[]{R.drawable.loop_repeat_off, R.drawable.loop_all, R.drawable.loop_one, R.drawable.loop_shuffle};
        String[] titles = new String[]{"Repeat Off", "Repeat All", "Repeat One", "Shuffle"};
        String[] descriptions = new String[]{
                "Stop when the playlist ends",
                "Repeat the entire playlist",
                "Repeat the current song continuously",
                "Play songs in random order"
        };
        for (int i = 0; i < modes.length; i++) {
            int mode = modes[i];
            boolean selected = mode == loopMode;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            GradientDrawable rowBackground = new GradientDrawable();
            rowBackground.setColor(selected ? Color.rgb(255, 240, 230) : Color.TRANSPARENT);
            rowBackground.setCornerRadius(dp(12));
            row.setBackground(rowBackground);

            ImageView icon = new ImageView(this);
            icon.setImageResource(icons[i]);
            icon.setColorFilter(selected ? ACCENT : TEXT);
            icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            row.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));

            LinearLayout textBox = new LinearLayout(this);
            textBox.setOrientation(LinearLayout.VERTICAL);
            textBox.setPadding(dp(12), 0, 0, 0);
            row.addView(textBox, new LinearLayout.LayoutParams(0, -2, 1));

            TextView name = bodyText(tr(titles[i]), 16, selected ? ACCENT : TEXT);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            textBox.addView(name);
            TextView description = bodyText(tr(descriptions[i]), 13, MUTED);
            description.setPadding(0, dp(3), 0, 0);
            textBox.addView(description);

            row.setOnClickListener(view -> {
                setLoopMode(mode);
                dialog.dismiss();
            });
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.setMargins(0, 0, 0, dp(4));
            panel.addView(row, rowParams);
        }

        dialog.setContentView(panel);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            window.setWindowAnimations(R.style.LoopModeDialogAnimation);
        }
        dialog.show();
        if (window != null) {
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    private void setLoopMode(int mode) {
        loopMode = mode;
        appPrefs.edit().putInt("loop_mode", loopMode).apply();
        if (loopModeButton != null) {
            loopModeButton.setImageResource(loopModeIconRes());
        }
        applyLoopModeToController();
    }

    private int loopModeIconRes() {
        if (loopMode == LOOP_MODE_OFF) {
            return R.drawable.loop_repeat_off;
        }
        if (loopMode == LOOP_MODE_ONE) {
            return R.drawable.loop_one;
        }
        if (loopMode == LOOP_MODE_SHUFFLE) {
            return R.drawable.loop_shuffle;
        }
        return R.drawable.loop_all;
    }

    private void applyLoopModeToController() {
        if (controller == null) {
            return;
        }
        controller.setShuffleModeEnabled(loopMode == LOOP_MODE_SHUFFLE);
        if (loopMode == LOOP_MODE_OFF) {
            controller.setRepeatMode(Player.REPEAT_MODE_OFF);
        } else if (loopMode == LOOP_MODE_ONE) {
            controller.setRepeatMode(Player.REPEAT_MODE_ONE);
        } else {
            controller.setRepeatMode(Player.REPEAT_MODE_ALL);
        }
    }

    private void playAt(int index) {
        playAt(index, detailBackToPlaylist ? selectedPlaylist() : null);
    }

    private void playAt(int index, PlaylistManager source) {
        if (controller == null || index < 0 || index >= currentSongs.size()) {
            return;
        }
        Song song = currentSongs.get(index);
        int sourceCloudId = cloudPlaylist != null && source == cloudPlaylist.tracks ? cloudPlaylist.id : 0;
        monetizationManager.runAfterInterstitial(() -> {
            PlaylistManager target = source == null ? localPlaylist : source;
            int playlistIndex = target.indexOf(song.id);
            if (playlistIndex >= 0 && (source != null || (target == playlistManager && target.isPlaylistActive()))) {
                target.setCurrentIndex(playlistIndex);
            } else {
                target.setSingle(song);
            }
            playingCloudId = sourceCloudId;
            playlistManager = target;
            playPlaylistCurrent();
        });
    }

    private void playPlaylistCurrent() {
        if (controller == null) {
            return;
        }
        Song song = playlistManager.current();
        if (song == null || !song.canPlay()) {
            return;
        }
        playerBar.setVisibility(View.VISIBLE);
        playbackProgressBar.setVisibility(View.VISIBLE);
        setLoadingSong(song.id);
        List<MediaItem> mediaItems = buildPlaylistMediaItems();
        int startIndex = playlistManager.isPlaylistActive() ? Math.max(0, playlistManager.currentIndex()) : 0;
        controller.setMediaItems(mediaItems, startIndex, 0);
        applyLoopModeToController();
        controller.prepare();
        controller.play();
        updateNowPlaying(song);
        updatePlayerState();
        recordPlaybackForRatePrompt();
    }

    private List<MediaItem> buildPlaylistMediaItems() {
        List<MediaItem> mediaItems = new ArrayList<>();
        for (Song song : playlistManager.items()) {
            MediaMetadata metadata = new MediaMetadata.Builder()
                    .setTitle(song.name)
                    .setArtist(song.artist)
                    .setAlbumTitle(song.album)
                    .setArtworkUri(imageLoader.cachedUri(song.avatar))
                    .build();
            MediaItem item = new MediaItem.Builder()
                    .setUri(playbackUri(song))
                    .setMediaId(song.id)
                    .setMediaMetadata(metadata)
                    .build();
            mediaItems.add(item);
        }
        return mediaItems;
    }

    private void restoreLocalPlaylist() {
        try {
            JSONArray savedSongs = new JSONArray(appPrefs.getString(PREF_LOCAL_PLAYLIST, "[]"));
            for (int i = 0; i < savedSongs.length(); i++) {
                if (savedSongs.optJSONObject(i) != null) {
                    localPlaylist.add(new Song(savedSongs.optJSONObject(i)));
                }
            }
        } catch (Exception ignored) {
            localPlaylist.clear();
        }
        try {
            JSONArray saved = new JSONArray(appPrefs.getString("playlist_categories", "[]"));
            Map<String, Song> songsById = new HashMap<>();
            for (Song song : localPlaylist.playlistItems()) songsById.put(song.id, song);
            for (int i = 0; i < saved.length(); i++) {
                JSONArray entry = saved.optJSONArray(i);
                if (entry == null || entry.optString(0).isEmpty()) continue;
                PlaylistManager category = new PlaylistManager();
                for (int j = 1; j < entry.length(); j++) category.add(songsById.get(entry.optString(j)));
                categories.put(entry.optString(0), category);
            }
        } catch (org.json.JSONException ignored) {
            categories.clear();
        }
        for (Song song : localPlaylist.playlistItems()) {
            imageLoader.prefetch(song.avatar);
            ensureOfflineDownload(song);
        }
    }

    private void persistLocalPlaylist() {
        JSONArray songs = new JSONArray();
        for (Song song : localPlaylist.playlistItems()) {
            songs.put(song.toJson());
        }
        JSONArray saved = new JSONArray();
        for (Map.Entry<String, PlaylistManager> category : categories.entrySet()) {
            JSONArray entry = new JSONArray().put(category.getKey());
            for (Song song : category.getValue().playlistItems()) entry.put(song.id);
            saved.put(entry);
        }
        appPrefs.edit().putString(PREF_LOCAL_PLAYLIST, songs.toString())
                .putString("playlist_categories", saved.toString()).apply();
    }

    private String offlineFileName(Song song) {
        String safeId = song.id == null ? "" : song.id.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (safeId.isEmpty()) {
            safeId = String.valueOf(song.mp3.hashCode());
        }
        return "heartbeat_" + safeId + ".mp3";
    }

    private File offlineFile(Song song) {
        File musicDirectory = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        return musicDirectory == null ? null : new File(musicDirectory, offlineFileName(song));
    }

    private Uri playbackUri(Song song) {
        File file = offlineFile(song);
        if (file != null && file.isFile() && file.length() > 0L && isOfflineDownloadComplete(song)) {
            return Uri.fromFile(file);
        }
        return Uri.parse(song.mp3);
    }

    private boolean isOfflineDownloadComplete(Song song) {
        if (downloadManager == null) {
            return false;
        }
        long downloadId = appPrefs.getLong(PREF_OFFLINE_DOWNLOAD_PREFIX + song.id, -1L);
        if (downloadId < 0L) {
            return true;
        }
        try (Cursor cursor = downloadManager.query(
                new DownloadManager.Query().setFilterById(downloadId))) {
            return cursor != null
                    && cursor.moveToFirst()
                    && cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    == DownloadManager.STATUS_SUCCESSFUL;
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean ensureOfflineDownload(Song song) {
        if (song == null || !song.canPlay() || downloadManager == null) {
            return false;
        }
        if (song.isLocal()) {
            return true;
        }
        File file = offlineFile(song);
        if (file == null) {
            return false;
        }
        String downloadKey = PREF_OFFLINE_DOWNLOAD_PREFIX + song.id;
        long downloadId = appPrefs.getLong(downloadKey, -1L);
        if (downloadId >= 0L) {
            int status = -1;
            try (Cursor cursor = downloadManager.query(
                    new DownloadManager.Query().setFilterById(downloadId))) {
                if (cursor != null && cursor.moveToFirst()) {
                    status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                }
            } catch (Exception ignored) {
            }
            if (status == DownloadManager.STATUS_PENDING
                    || status == DownloadManager.STATUS_RUNNING
                    || status == DownloadManager.STATUS_PAUSED) {
                return true;
            }
            if (status == DownloadManager.STATUS_SUCCESSFUL && file.isFile() && file.length() > 0L) {
                return true;
            }
            try {
                downloadManager.remove(downloadId);
            } catch (Exception ignored) {
            }
            appPrefs.edit().remove(downloadKey).apply();
            if (file.exists()) {
                file.delete();
            }
        } else if (file.isFile() && file.length() > 0L) {
            return true;
        }

        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(song.mp3));
            request.setTitle(song.name);
            request.setDescription("Saving for offline playback");
            request.setMimeType("audio/mpeg");
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_MUSIC, offlineFileName(song));
            long queuedId = downloadManager.enqueue(request);
            appPrefs.edit().putLong(downloadKey, queuedId).apply();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void removeOfflineSong(Song song) {
        if (song == null) {
            return;
        }
        String downloadKey = PREF_OFFLINE_DOWNLOAD_PREFIX + song.id;
        long downloadId = appPrefs.getLong(downloadKey, -1L);
        if (downloadManager != null && downloadId >= 0L) {
            try {
                downloadManager.remove(downloadId);
            } catch (Exception ignored) {
            }
        }
        appPrefs.edit().remove(downloadKey).apply();
        File file = offlineFile(song);
        if (file != null && file.exists()) {
            file.delete();
        }
    }

    private void updateNowPlaying(Song song) {
        currentPlayingSong = song;
        if (song == null) {
            nowPlayingTitleView.setText(tr("Choose a song to play"));
            nowPlayingArtistView.setText("Heart Beat Play");
        } else {
            nowPlayingTitleView.setText(song.name);
            nowPlayingArtistView.setText(song.artist.isEmpty() ? "Heart Beat Play" : song.artist);
        }
        updatePlaylistButtons();
    }

    private void addToPlaylist(Song song) {
        if (song == null || !song.canPlay()) {
            Toast.makeText(this, tr("This song has no playable audio file."), Toast.LENGTH_SHORT).show();
            return;
        }
        boolean canShare = accountLoggedIn && ("https".equalsIgnoreCase(Uri.parse(song.mp3).getScheme())
                || "http".equalsIgnoreCase(Uri.parse(song.mp3).getScheme()));
        if (!canShare) {
            selectLocalCategory(song);
            return;
        }
        new AlertDialog.Builder(this).setTitle(tr("Save to playlist"))
                .setItems(new String[]{tr("Category Local"), tr("Cloud Playlist")}, (dialog, index) -> {
                    if (index == 0) selectLocalCategory(song);
                    else selectCloudPlaylist(song);
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void saveLocalSong(Song song, String categoryName) {
        boolean added = localPlaylist.add(song);
        PlaylistManager category = categories.get(categoryName);
        boolean assigned = category != null && category.add(song);
        if (added || assigned) {
            persistLocalPlaylist();
            imageLoader.prefetch(song.avatar);
            ensureOfflineDownload(song);
            if (assigned && category == playlistManager) syncEditedQueue();
            if (!showingDetail && "Playlist".equals(lastHeading)) renderPlaylistScreen();
        }
        Toast.makeText(this, added || assigned ? tr("Song saved to playlist.")
                : tr("Song is already in the playlist."), Toast.LENGTH_SHORT).show();
        if (playlistManager != localPlaylist) return;
        int currentIndex = playlistManager.indexOf(currentPlayingSong == null ? song.id : currentPlayingSong.id);
        if (currentIndex >= 0) {
            boolean queueNeedsSync = added || !playlistManager.isPlaylistActive()
                    || (controller != null && controller.getMediaItemCount() != playlistManager.playlistItems().size());
            playlistManager.setCurrentIndex(currentIndex);
            if (queueNeedsSync) syncEditedQueue();
        }
        updatePlaylistButtons();
    }

    private void syncEditedQueue() {
        if (controller == null || controller.getCurrentMediaItem() == null) return;
        if (!playlistManager.isPlaylistActive()) {
            if (playlistManager.playlistItems().isEmpty() && playlistManager.current() == null) stopAndHidePlayer();
            return;
        }
        int index = playlistManager.indexOf(controller.getCurrentMediaItem().mediaId);
        long position = index < 0 ? 0L : Math.max(0L, controller.getCurrentPosition());
        if (index < 0) index = playlistManager.currentIndex();
        playlistManager.setCurrentIndex(index);
        controller.setMediaItems(buildPlaylistMediaItems(), index, position);
        applyLoopModeToController();
        controller.prepare();
        updatePlaylistButtons();
    }

    private void playNextFromPlaylist() {
        if (!playlistManager.isPlaylistActive() || playlistManager.playlistItems().isEmpty() || controller == null) {
            return;
        }
        if (playlistManager.hasMultiple()) {
            controller.seekToNextMediaItem();
        } else {
            controller.seekTo(0L);
        }
    }

    private void playPreviousFromPlaylist() {
        if (!playlistManager.isPlaylistActive() || playlistManager.playlistItems().isEmpty() || controller == null) {
            return;
        }
        if (playlistManager.hasMultiple()) {
            controller.seekToPreviousMediaItem();
        } else {
            controller.seekTo(0L);
        }
    }

    private String formatPlaybackTime(long milliseconds) {
        long totalSeconds = Math.max(0L, milliseconds) / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        return hours > 0L
                ? String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
                : String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    private void updatePlaylistButtons() {
        int visibility = playlistManager.isPlaylistActive() && !playlistManager.playlistItems().isEmpty()
                ? View.VISIBLE : View.GONE;
        if (prevButton != null) {
            prevButton.setVisibility(visibility);
        }
        if (nextButton != null) {
            nextButton.setVisibility(visibility);
        }
    }

    private void playOrToggleAt(int index) {
        if (controller == null || index < 0 || index >= currentSongs.size()) {
            return;
        }
        Song song = currentSongs.get(index);
        String currentMediaId = controller.getCurrentMediaItem() == null ? "" : controller.getCurrentMediaItem().mediaId;
        if (song.id.equals(currentMediaId)) {
            playerBar.setVisibility(View.VISIBLE);
            if (controller.isPlaying()) {
                controller.pause();
            } else {
                playbackProgressBar.setVisibility(View.VISIBLE);
                controller.play();
            }
            updatePlayerState();
            return;
        }
        playAt(index);
    }

    private void stopAndHidePlayer() {
        if (controller != null) {
            controller.stop();
            controller.clearMediaItems();
        }
        playbackProgressBar.setVisibility(View.GONE);
        playbackPositionBar.setProgress(0);
        if (playbackTimeView != null) {
            playbackTimeView.setText("00:00 / 00:00");
        }
        playerBar.setVisibility(View.GONE);
        playingCloudId = 0;
        playlistManager.setSingle(null);
        updateNowPlaying(null);
        detailSongId = "";
        currentPlayingSong = null;
        updatePlayerState();
    }

    private void showCurrentPlayingDetail() {
        if (currentPlayingSong == null) {
            Toast.makeText(this, tr("No song is currently playing."), Toast.LENGTH_SHORT).show();
            return;
        }
        int index = findSongIndex(currentPlayingSong.id);
        if (index < 0) {
            currentSongs.add(0, currentPlayingSong);
            index = 0;
        }
        detailBackToPlaylist = "Playlist".equals(lastHeading);
        showSongDetail(currentPlayingSong, index);
    }

    private int findSongIndex(String songId) {
        for (int i = 0; i < currentSongs.size(); i++) {
            if (currentSongs.get(i).id.equals(songId)) {
                return i;
            }
        }
        return -1;
    }

    private void shareSong(Song song) {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        if (song.isLocal()) {
            shareIntent.setType("audio/*");
            shareIntent.putExtra(Intent.EXTRA_STREAM, Uri.parse(song.mp3));
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } else {
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, song.name);
            shareIntent.putExtra(Intent.EXTRA_TEXT, song.name + "\n" + song.url);
        }
        startActivity(Intent.createChooser(shareIntent, "Share"));
    }

    private void shareText(String title, String url) {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, title);
        shareIntent.putExtra(Intent.EXTRA_TEXT, title + (url == null || url.isEmpty() ? "" : "\n" + url));
        startActivity(Intent.createChooser(shareIntent, tr("Share")));
    }

    private void startMp3Export(Song song) {
        if (song == null || !song.canPlay()) {
            Toast.makeText(this, tr("This song has no MP3 file to export."), Toast.LENGTH_SHORT).show();
            return;
        }
        String fileName = song.name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (fileName.isEmpty()) {
            fileName = "heartbeat-song";
        }
        if (!fileName.toLowerCase(Locale.US).endsWith(".mp3")) {
            fileName += ".mp3";
        }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/mpeg");
        intent.putExtra(Intent.EXTRA_TITLE, fileName);
        pendingExportSong = song;
        try {
            startActivityForResult(intent, EXPORT_MP3_REQUEST);
        } catch (ActivityNotFoundException e) {
            pendingExportSong = null;
            Toast.makeText(this, tr("No file browser is available."), Toast.LENGTH_LONG).show();
        }
    }

    private void exportMp3(Song song, Uri destination) {
        Toast.makeText(this, tr("Exporting MP3..."), Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(song.mp3).openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                connection.setInstanceFollowRedirects(true);
                int responseCode = connection.getResponseCode();
                if (responseCode < 200 || responseCode >= 300) {
                    throw new IllegalStateException("Download failed (HTTP " + responseCode + ")");
                }
                try (InputStream input = connection.getInputStream();
                     OutputStream output = getContentResolver().openOutputStream(destination, "w")) {
                    if (output == null) {
                        throw new IllegalStateException("Could not open the selected file.");
                    }
                    byte[] buffer = new byte[16 * 1024];
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        output.write(buffer, 0, read);
                    }
                    output.flush();
                }
                runOnUiThread(() -> Toast.makeText(this, tr("MP3 exported successfully."), Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                        e.getMessage() == null ? "Could not export the MP3 file." : e.getMessage(),
                        Toast.LENGTH_LONG).show());
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }, "mp3-export").start();
    }

    private void recordPlaybackForRatePrompt() {
        if (!"mobile".equals(BuildConfig.FLAVOR) || appPrefs.getBoolean("rate_prompt_completed", false)) {
            return;
        }
        int playCount = appPrefs.getInt("rate_prompt_play_count", 0) + 1;
        appPrefs.edit().putInt("rate_prompt_play_count", playCount).apply();
        int nextPromptAt = appPrefs.getInt("rate_prompt_next_at", 5);
        if (playCount >= nextPromptAt) {
            playbackPositionHandler.postDelayed(this::showRatePrompt, 1500L);
        }
    }

    private void showRatePrompt() {
        showRatePrompt(false);
    }

    void showRatePromptFromMenu() {
        showRatePrompt(true);
    }

    private void showRatePrompt(boolean force) {
        if (ratePromptVisible || isFinishing()
                || (!force && appPrefs.getBoolean("rate_prompt_completed", false))) {
            return;
        }
        ratePromptVisible = true;
        Dialog dialog = new Dialog(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(18), dp(20), dp(18));
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.WHITE);
        background.setCornerRadius(dp(20));
        panel.setBackground(background);

        TextView stars = bodyText("★★★★★", 24, ACCENT);
        stars.setGravity(Gravity.CENTER);
        panel.addView(stars);
        TextView title = bodyText(tr("Enjoying Heartbeat Music?"), 19, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(4), 0, dp(5));
        panel.addView(title);
        TextView message = bodyText(tr("Your 5-star review helps more music lovers find the app."), 14, MUTED);
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, 0, 0, dp(14));
        panel.addView(message);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(buttons, new LinearLayout.LayoutParams(-1, dp(46)));
        TextView later = actionButton("Later");
        later.setTextColor(MUTED);
        later.setBackgroundColor(Color.rgb(255, 240, 230));
        buttons.addView(later, new LinearLayout.LayoutParams(0, -1, 1));
        TextView rate = actionButton("Rate 5 stars");
        LinearLayout.LayoutParams rateParams = new LinearLayout.LayoutParams(0, -1, 1);
        rateParams.setMargins(dp(10), 0, 0, 0);
        buttons.addView(rate, rateParams);

        Runnable remindLater = () -> appPrefs.edit()
                .putInt("rate_prompt_next_at", appPrefs.getInt("rate_prompt_play_count", 0) + 20)
                .apply();
        later.setOnClickListener(view -> {
            remindLater.run();
            dialog.dismiss();
        });
        rate.setOnClickListener(view -> {
            appPrefs.edit().putBoolean("rate_prompt_completed", true).apply();
            dialog.dismiss();
            openStoreRating();
        });
        dialog.setOnCancelListener(value -> remindLater.run());
        dialog.setOnDismissListener(value -> ratePromptVisible = false);
        dialog.setContentView(panel);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            window.setWindowAnimations(R.style.LoopModeDialogAnimation);
        }
        dialog.show();
        if (window != null) {
            window.getDecorView().setPadding(dp(16), 0, dp(16), dp(18));
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    void shareApp() {
        shareText(tr("Heartbeat Music"), PLAY_URL);
    }

    private void openStoreRating() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + PLAY_PACKAGE)));
        } catch (ActivityNotFoundException e) {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_URL)));
        }
    }

    private void updatePlayerState() {
        if (controller != null && controller.isPlaying()) {
            playPauseButton.setImageResource(android.R.drawable.ic_media_pause);
        } else {
            playPauseButton.setImageResource(android.R.drawable.ic_media_play);
        }
        updateDetailPlayIcon();
    }

    private void updateDetailPlayIcon() {
        if (detailPlayIcon == null) {
            return;
        }
        boolean detailSongIsPlaying = false;
        if (controller != null && controller.isPlaying() && controller.getCurrentMediaItem() != null) {
            String mediaId = controller.getCurrentMediaItem().mediaId;
            detailSongIsPlaying = mediaId != null && mediaId.equals(detailSongId);
        }
        detailPlayIcon.setImageResource(detailSongIsPlaying ? R.drawable.pause : R.drawable.play);
        if (detailWaveView != null) {
            detailWaveView.setVisibility(detailSongIsPlaying ? View.VISIBLE : View.GONE);
            if (detailSongIsPlaying) {
                detailWaveView.start();
            } else {
                detailWaveView.stop();
            }
        }
    }

    private void showError(String message) {
        progressBar.setVisibility(View.GONE);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void scrollToTop() {
        if (mainScrollView != null) {
            mainScrollView.post(() -> mainScrollView.scrollTo(0, 0));
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onBackPressed() {
        if (showingDetail) {
            if (detailBackToPlaylist) {
                renderPlaylistScreen();
            } else if (currentArtistDetail != null) {
                loadMenuItems("Artists", "artists", R.drawable.singer);
            } else if (currentGenreDetail != null) {
                loadMenuItems("Genres", "genres", R.drawable.genre);
            } else if (showingHomeTabs) {
                renderHomeTabs(currentHomeTab);
            } else {
                renderSongs(lastHeading, new ArrayList<>(currentSongs));
            }
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == AVATAR_CAMERA || requestCode == AVATAR_PICKER) {
            if (profileMedia != null) profileMedia.receivePhoto(requestCode, resultCode, data);
            return;
        }
        if (requestCode == EXPORT_MP3_REQUEST) {
            Song song = pendingExportSong;
            pendingExportSong = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null && song != null) {
                exportMp3(song, data.getData());
            }
            return;
        }
        if (requestCode == ADD_DEVICE_AUDIO_REQUEST) {
            if (resultCode == RESULT_OK && data != null) {
                addSelectedDeviceAudio(data);
            }
            return;
        }
        if (requestCode != VOICE_SEARCH_REQUEST || resultCode != RESULT_OK || data == null) {
            return;
        }
        ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (results == null || results.isEmpty()) {
            return;
        }
        String query = results.get(0).trim();
        if (query.isEmpty()) {
            return;
        }
        searchInput.setText(query);
        searchInput.setSelection(searchInput.getText().length());
        loadSearch(query);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PROFILE_LOCATION) {
            if (profileMedia != null && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                profileMedia.requestLocation();
            } else if (profileMedia != null) {
                Toast.makeText(this, tr("Location permission was not granted."), Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (requestCode != AUDIO_PERMISSION_REQUEST) {
            return;
        }
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            loadDeviceSongs(true);
        } else {
            currentHomeTab = "device";
            deviceLoading = false;
            deviceScanStarted = false;
            rebuildDeviceSongs();
            renderHomeTabs("device");
            Toast.makeText(this, tr("Audio permission is required to browse device music."), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onDestroy() {
        if (profileMedia != null) profileMedia.close();
        cancelSleepTimerRunnableOnly();
        playbackPositionHandler.removeCallbacks(playbackPositionRunnable);
        monetizationManager.destroy();
        if (controller != null) {
            controller.removeListener(playerListener);
            controller.release();
            controller = null;
        }
        super.onDestroy();
    }
}
