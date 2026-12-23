package com.toust.tape;

import android.Manifest;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private SessionManager session;
    private SubsonicClient client;
    private ListenableFuture<MediaController> controllerFuture;
    private MediaController player;

    private View viewHome, viewSearch, viewLibrary, viewPlaylists, viewDetail, miniPlayer;
    private TextView tvHeaderTitle, tvDetailTitle, tvDetailSubtitle;
    private ImageButton btnBackDetail, btnLogout;
    private ImageView ivDetailCover, ivMiniCover;
    private MaterialButton btnDetailPlayAll;
    private ProgressBar pbGlobal, pbMiniProgress;
    private TextView tvMiniTitle, tvMiniArtist;
    private ImageButton btnMiniPlayPause, btnMiniNext;
    private BottomNavigationView bottomNav;

    private AlbumAdapter recentAdapter, newestAdapter, searchAlbumAdapter, libraryAdapter;
    private SongAdapter quickMixAdapter, searchSongAdapter, detailSongAdapter;
    private PlaylistAdapter playlistAdapter;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;
    private boolean libraryLoaded = false;
    private boolean playlistsLoaded = false;
    private int currentTabId = R.id.nav_home;

    private BottomSheetDialog nowPlayingDialog;
    private ImageView ivFullCover;
    private TextView tvFullTitle, tvFullArtist, tvFullElapsed, tvFullDuration;
    private SeekBar sbFullProgress;
    private FloatingActionButton btnFullPlayPause;
    private ImageButton btnFullShuffle, btnFullRepeat;
    private boolean userSeeking = false;

    private final Runnable progressUpdater = new Runnable() {
        @Override
        public void run() {
            updateProgressUi();
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        session = new SessionManager(this);
        if (!session.isLoggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        client = new SubsonicClient(session);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_main);

        View root = findViewById(R.id.rootContainer);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        requestNotificationPermissionIfNeeded();
        bindViews();
        setupAdapters();
        setupListeners();
        loadHome();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (viewDetail.getVisibility() == View.VISIBLE) {
                    closeDetail();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        SessionToken token = new SessionToken(this, new ComponentName(this, PlaybackService.class));
        controllerFuture = new MediaController.Builder(this, token).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                player = controllerFuture.get();
                player.addListener(playerListener);
                syncPlayerUi();
            } catch (Exception ignored) {
            }
        }, MoreExecutors.directExecutor());
        handler.post(progressUpdater);
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(progressUpdater);
        if (player != null) {
            player.removeListener(playerListener);
        }
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
        }
        super.onStop();
    }

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            syncPlayerUi();
        }

        @Override
        public void onMediaItemTransition(MediaItem mediaItem, int reason) {
            syncPlayerUi();
        }

        @Override
        public void onShuffleModeEnabledChanged(boolean shuffleModeEnabled) {
            syncPlayerUi();
        }

        @Override
        public void onRepeatModeChanged(int repeatMode) {
            syncPlayerUi();
        }

        @Override
        public void onPlaybackStateChanged(int playbackState) {
            if (playbackState == Player.STATE_ENDED && activeQueueIndex + 1 < activeQueue.size()) {
                playSongAtActiveIndex(activeQueueIndex + 1);
            }
        }
    };

    private void bindViews() {
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle);
        btnBackDetail = findViewById(R.id.btnBackDetail);
        btnLogout = findViewById(R.id.btnLogout);
        pbGlobal = findViewById(R.id.pbGlobal);

        viewHome = findViewById(R.id.viewHome);
        viewSearch = findViewById(R.id.viewSearch);
        viewLibrary = findViewById(R.id.viewLibrary);
        viewPlaylists = findViewById(R.id.viewPlaylists);
        viewDetail = findViewById(R.id.viewDetail);

        ivDetailCover = findViewById(R.id.ivDetailCover);
        tvDetailTitle = findViewById(R.id.tvDetailTitle);
        tvDetailSubtitle = findViewById(R.id.tvDetailSubtitle);
        btnDetailPlayAll = findViewById(R.id.btnDetailPlayAll);

        miniPlayer = findViewById(R.id.miniPlayer);
        ivMiniCover = findViewById(R.id.ivMiniCover);
        tvMiniTitle = findViewById(R.id.tvMiniTitle);
        tvMiniArtist = findViewById(R.id.tvMiniArtist);
        btnMiniPlayPause = findViewById(R.id.btnMiniPlayPause);
        btnMiniNext = findViewById(R.id.btnMiniNext);
        pbMiniProgress = findViewById(R.id.pbMiniProgress);
        bottomNav = findViewById(R.id.bottomNav);
    }

    private void setupAdapters() {
        recentAdapter = new AlbumAdapter(client, false, this::openAlbum);
        newestAdapter = new AlbumAdapter(client, false, this::openAlbum);
        searchAlbumAdapter = new AlbumAdapter(client, false, this::openAlbum);
        libraryAdapter = new AlbumAdapter(client, true, this::openAlbum);

        quickMixAdapter = new SongAdapter(client, this::playQueue);
        searchSongAdapter = new SongAdapter(client, this::playQueue);
        detailSongAdapter = new SongAdapter(client, this::playQueue);

        playlistAdapter = new PlaylistAdapter(client, this::openPlaylist);

        RecyclerView rvRecent = findViewById(R.id.rvRecentAlbums);
        rvRecent.setLayoutManager(new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false));
        rvRecent.setAdapter(recentAdapter);

        RecyclerView rvNewest = findViewById(R.id.rvNewestAlbums);
        rvNewest.setLayoutManager(new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false));
        rvNewest.setAdapter(newestAdapter);

        RecyclerView rvMix = findViewById(R.id.rvQuickMix);
        rvMix.setLayoutManager(new LinearLayoutManager(this));
        rvMix.setAdapter(quickMixAdapter);

        RecyclerView rvSearchAlbums = findViewById(R.id.rvSearchAlbums);
        rvSearchAlbums.setLayoutManager(new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false));
        rvSearchAlbums.setAdapter(searchAlbumAdapter);

        RecyclerView rvSearchSongs = findViewById(R.id.rvSearchSongs);
        rvSearchSongs.setLayoutManager(new LinearLayoutManager(this));
        rvSearchSongs.setAdapter(searchSongAdapter);

        RecyclerView rvLibrary = findViewById(R.id.viewLibrary);
        rvLibrary.setLayoutManager(new GridLayoutManager(this, 2));
        rvLibrary.setAdapter(libraryAdapter);

        RecyclerView rvPlaylists = findViewById(R.id.viewPlaylists);
        rvPlaylists.setLayoutManager(new LinearLayoutManager(this));
        rvPlaylists.setAdapter(playlistAdapter);

        RecyclerView rvDetail = findViewById(R.id.rvDetailSongs);
        rvDetail.setLayoutManager(new LinearLayoutManager(this));
        rvDetail.setAdapter(detailSongAdapter);
    }

    private void setupListeners() {
        btnBackDetail.setOnClickListener(v -> closeDetail());
        btnLogout.setOnClickListener(v -> confirmLogout());
        tvHeaderTitle.setOnLongClickListener(v -> {
            showDiagnosticsDialog(null);
            return true;
        });

        bottomNav.setOnItemSelectedListener(item -> {
            currentTabId = item.getItemId();
            closeDetail();
            showTab(currentTabId);
            return true;
        });

        TextInputEditText etSearch = findViewById(R.id.etSearch);
        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            String q = v.getText() != null ? v.getText().toString().trim() : "";
            if (!q.isEmpty()) performSearch(q);
            return true;
        });
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (searchRunnable != null) handler.removeCallbacks(searchRunnable);
                String q = s.toString().trim();
                if (q.isEmpty()) {
                    searchAlbumAdapter.setItems(new ArrayList<>());
                    searchSongAdapter.setItems(new ArrayList<>());
                    return;
                }
                searchRunnable = () -> performSearch(q);
                handler.postDelayed(searchRunnable, 350);
            }
        });

        btnMiniPlayPause.setOnClickListener(v -> togglePlayPause());
        btnMiniNext.setOnClickListener(v -> {
            if (activeQueueIndex + 1 < activeQueue.size()) {
                playSongAtActiveIndex(activeQueueIndex + 1);
            }
        });
        miniPlayer.setOnClickListener(v -> showNowPlayingSheet());

        btnDetailPlayAll.setOnClickListener(v -> {
            List<Models.Song> songs = detailSongAdapter.getItems();
            if (!songs.isEmpty()) playQueue(songs, 0);
        });
    }

    private void showTab(int tabId) {
        viewHome.setVisibility(tabId == R.id.nav_home ? View.VISIBLE : View.GONE);
        viewSearch.setVisibility(tabId == R.id.nav_search ? View.VISIBLE : View.GONE);
        viewLibrary.setVisibility(tabId == R.id.nav_library ? View.VISIBLE : View.GONE);
        viewPlaylists.setVisibility(tabId == R.id.nav_playlists ? View.VISIBLE : View.GONE);

        if (tabId == R.id.nav_home) {
            tvHeaderTitle.setText(getGreeting());
        } else if (tabId == R.id.nav_search) {
            tvHeaderTitle.setText("Buscar");
        } else if (tabId == R.id.nav_library) {
            tvHeaderTitle.setText("Álbumes");
            if (!libraryLoaded) loadLibrary();
        } else if (tabId == R.id.nav_playlists) {
            tvHeaderTitle.setText("Playlists");
            if (!playlistsLoaded) loadPlaylists();
        }
    }

    private String getGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) return "Buenos días";
        if (hour < 20) return "Buenas tardes";
        return "Buenas noches";
    }

    private void loadHome() {
        tvHeaderTitle.setText(getGreeting());
        pbGlobal.setVisibility(View.VISIBLE);

        client.getAlbumList("recent", 15, new SubsonicClient.Callback<List<Models.Album>>() {
            @Override
            public void onSuccess(List<Models.Album> result) {
                if (result.isEmpty()) {
                    client.getAlbumList("random", 15, new SubsonicClient.Callback<List<Models.Album>>() {
                        @Override
                        public void onSuccess(List<Models.Album> fallback) {
                            recentAdapter.setItems(fallback);
                            pbGlobal.setVisibility(View.GONE);
                            if (fallback.isEmpty()) {
                                Toast.makeText(MainActivity.this, "Inicio: el servidor devolvió 0 álbumes", Toast.LENGTH_LONG).show();
                            }
                        }
                        @Override
                        public void onError(String message) {
                            pbGlobal.setVisibility(View.GONE);
                            Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    });
                } else {
                    recentAdapter.setItems(result);
                    pbGlobal.setVisibility(View.GONE);
                }
            }
            @Override
            public void onError(String message) {
                pbGlobal.setVisibility(View.GONE);
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });

        client.getAlbumList("newest", 15, new SubsonicClient.Callback<List<Models.Album>>() {
            @Override
            public void onSuccess(List<Models.Album> result) {
                newestAdapter.setItems(result);
            }
            @Override
            public void onError(String message) {
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });

        client.getRandomSongs(20, new SubsonicClient.Callback<List<Models.Song>>() {
            @Override
            public void onSuccess(List<Models.Song> result) {
                quickMixAdapter.setItems(result);
                if (result.isEmpty()) {
                    Toast.makeText(MainActivity.this, "Mix rápido: 0 canciones recibidas", Toast.LENGTH_LONG).show();
                }
            }
            @Override
            public void onError(String message) {
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadLibrary() {
        pbGlobal.setVisibility(View.VISIBLE);
        client.getAlbumList("alphabeticalByName", 60, new SubsonicClient.Callback<List<Models.Album>>() {
            @Override
            public void onSuccess(List<Models.Album> result) {
                libraryLoaded = true;
                libraryAdapter.setItems(result);
                pbGlobal.setVisibility(View.GONE);
                if (result.isEmpty()) {
                    Toast.makeText(MainActivity.this, "Álbumes: el servidor devolvió 0 álbumes", Toast.LENGTH_LONG).show();
                }
            }
            @Override
            public void onError(String message) {
                pbGlobal.setVisibility(View.GONE);
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadPlaylists() {
        pbGlobal.setVisibility(View.VISIBLE);
        client.getPlaylists(new SubsonicClient.Callback<List<Models.Playlist>>() {
            @Override
            public void onSuccess(List<Models.Playlist> result) {
                playlistsLoaded = true;
                playlistAdapter.setItems(result);
                pbGlobal.setVisibility(View.GONE);
            }
            @Override
            public void onError(String message) {
                pbGlobal.setVisibility(View.GONE);
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void performSearch(String query) {
        client.search(query, new SubsonicClient.Callback<Models.SearchResult>() {
            @Override
            public void onSuccess(Models.SearchResult result) {
                searchAlbumAdapter.setItems(result.albums);
                searchSongAdapter.setItems(result.songs);
                if (result.albums.isEmpty() && result.songs.isEmpty()) {
                    Toast.makeText(MainActivity.this, "Sin resultados para \"" + query + "\"", Toast.LENGTH_SHORT).show();
                }
            }
            @Override
            public void onError(String message) {
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void openAlbum(Models.Album album) {
        viewDetail.setVisibility(View.VISIBLE);
        btnBackDetail.setVisibility(View.VISIBLE);
        tvHeaderTitle.setText(album.name);
        tvDetailTitle.setText(album.name);
        tvDetailSubtitle.setText(album.artist + (album.year > 0 ? " · " + album.year : ""));
        ImageLoader.getInstance().load(client.getCoverArtUrl(album.coverArt, 500), ivDetailCover, R.drawable.ic_album_placeholder);
        detailSongAdapter.setItems(new ArrayList<>());
        pbGlobal.setVisibility(View.VISIBLE);

        client.getAlbumSongs(album.id, new SubsonicClient.Callback<List<Models.Song>>() {
            @Override
            public void onSuccess(List<Models.Song> result) {
                detailSongAdapter.setItems(result);
                pbGlobal.setVisibility(View.GONE);
                if (result.isEmpty()) {
                    Toast.makeText(MainActivity.this, "Álbum vacío (0 canciones recibidas)", Toast.LENGTH_LONG).show();
                }
            }
            @Override
            public void onError(String message) {
                pbGlobal.setVisibility(View.GONE);
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openPlaylist(Models.Playlist playlist) {
        viewDetail.setVisibility(View.VISIBLE);
        btnBackDetail.setVisibility(View.VISIBLE);
        tvHeaderTitle.setText(playlist.name);
        tvDetailTitle.setText(playlist.name);
        tvDetailSubtitle.setText(playlist.songCount + (playlist.songCount == 1 ? " canción" : " canciones"));
        ImageLoader.getInstance().load(client.getCoverArtUrl(playlist.coverArt, 500), ivDetailCover, R.drawable.ic_album_placeholder);
        detailSongAdapter.setItems(new ArrayList<>());
        pbGlobal.setVisibility(View.VISIBLE);

        client.getPlaylistSongs(playlist.id, new SubsonicClient.Callback<List<Models.Song>>() {
            @Override
            public void onSuccess(List<Models.Song> result) {
                detailSongAdapter.setItems(result);
                pbGlobal.setVisibility(View.GONE);
                if (result.isEmpty()) {
                    Toast.makeText(MainActivity.this, "Playlist vacía (0 canciones recibidas de " + playlist.songCount + ")", Toast.LENGTH_LONG).show();
                }
            }
            @Override
            public void onError(String message) {
                pbGlobal.setVisibility(View.GONE);
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void closeDetail() {
        viewDetail.setVisibility(View.GONE);
        btnBackDetail.setVisibility(View.GONE);
        showTab(currentTabId);
    }

    private List<Models.Song> activeQueue = new ArrayList<>();
    private int activeQueueIndex = -1;

    private void playQueue(List<Models.Song> queue, int startIndex) {
        if (player == null || queue == null || queue.isEmpty()) return;
        activeQueue = new ArrayList<>(queue);
        activeQueueIndex = Math.max(0, Math.min(startIndex, activeQueue.size() - 1));
        playSongAtActiveIndex(activeQueueIndex);
    }

    private void playSongAtActiveIndex(int index) {
        if (player == null || activeQueue.isEmpty() || index < 0 || index >= activeQueue.size()) return;
        activeQueueIndex = index;
        Models.Song s = activeQueue.get(index);

        if (s.id != null && s.id.startsWith("yt:")) {
            String videoId = s.id.substring(3);
            startStream(s.title, s.artist, s.album, s.coverArt, client.getDiscoveryStreamUrl(videoId));
            return;
        }

        String query = (s.title + " " + s.artist).trim();
        Toast.makeText(this, "Buscando audio: " + s.title + "...", Toast.LENGTH_SHORT).show();
        client.resolveOnlineTrack(query, new SubsonicClient.Callback<org.json.JSONObject>() {
            @Override
            public void onSuccess(org.json.JSONObject obj) {
                String videoId = obj.optString("id", "");
                String thumb = obj.optString("thumbnail", s.coverArt);
                if (videoId.isEmpty()) {
                    Toast.makeText(MainActivity.this, "No se encontró stream para " + s.title, Toast.LENGTH_SHORT).show();
                    return;
                }
                startStream(s.title, s.artist, s.album, thumb, client.getDiscoveryStreamUrl(videoId));
            }

            @Override
            public void onError(String message) {
                Toast.makeText(MainActivity.this, "Error audio: " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void startStream(String title, String artist, String album, String coverUrl, String streamUrl) {
        if (player == null || streamUrl == null || streamUrl.isEmpty()) return;
        MediaMetadata.Builder meta = new MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album);
        if (coverUrl != null && !coverUrl.isEmpty()) {
            meta.setArtworkUri(Uri.parse(coverUrl));
        }
        MediaItem item = new MediaItem.Builder()
            .setMediaId(streamUrl)
            .setUri(streamUrl)
            .setMediaMetadata(meta.build())
            .build();
        player.setMediaItem(item);
        player.prepare();
        player.play();
        syncPlayerUi();
    }

    private void togglePlayPause() {
        if (player == null) return;
        if (player.isPlaying()) player.pause();
        else player.play();
    }

    private void syncPlayerUi() {
        if (player == null || player.getCurrentMediaItem() == null) {
            miniPlayer.setVisibility(View.GONE);
            return;
        }
        MediaMetadata meta = player.getCurrentMediaItem().mediaMetadata;
        String title = meta.title != null ? meta.title.toString() : "Sin título";
        String artist = meta.artist != null ? meta.artist.toString() : "";
        String cover = meta.artworkUri != null ? meta.artworkUri.toString() : null;
        int iconRes = player.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play;

        miniPlayer.setVisibility(View.VISIBLE);
        tvMiniTitle.setText(title);
        tvMiniArtist.setText(artist);
        btnMiniPlayPause.setImageResource(iconRes);
        ImageLoader.getInstance().load(cover, ivMiniCover, R.drawable.ic_album_placeholder);

        if (nowPlayingDialog != null && nowPlayingDialog.isShowing()) {
            tvFullTitle.setText(title);
            tvFullArtist.setText(artist);
            btnFullPlayPause.setImageResource(iconRes);
            ImageLoader.getInstance().load(cover, ivFullCover, R.drawable.ic_album_placeholder);
            btnFullShuffle.setColorFilter(ContextCompat.getColor(this,
                player.getShuffleModeEnabled() ? R.color.tt_accent : R.color.tt_text_secondary));
            btnFullRepeat.setColorFilter(ContextCompat.getColor(this,
                player.getRepeatMode() != Player.REPEAT_MODE_OFF ? R.color.tt_accent : R.color.tt_text_secondary));
        }
    }

    private void updateProgressUi() {
        if (player == null || player.getCurrentMediaItem() == null) return;
        long pos = Math.max(0L, player.getCurrentPosition());
        long dur = Math.max(0L, player.getDuration());
        if (dur > 0) {
            int p = (int) ((pos * 1000L) / dur);
            pbMiniProgress.setProgress(p);
            if (nowPlayingDialog != null && nowPlayingDialog.isShowing() && !userSeeking) {
                sbFullProgress.setMax((int) dur);
                sbFullProgress.setProgress((int) pos);
                tvFullElapsed.setText(formatMs(pos));
                tvFullDuration.setText(formatMs(dur));
            }
        }
    }

    private void showNowPlayingSheet() {
        if (player == null || player.getCurrentMediaItem() == null) return;
        nowPlayingDialog = new BottomSheetDialog(this);
        View sheet = LayoutInflater.from(this).inflate(R.layout.dialog_now_playing, null);
        nowPlayingDialog.setContentView(sheet);

        ivFullCover = sheet.findViewById(R.id.ivFullCover);
        tvFullTitle = sheet.findViewById(R.id.tvFullTitle);
        tvFullArtist = sheet.findViewById(R.id.tvFullArtist);
        tvFullElapsed = sheet.findViewById(R.id.tvFullElapsed);
        tvFullDuration = sheet.findViewById(R.id.tvFullDuration);
        sbFullProgress = sheet.findViewById(R.id.sbFullProgress);
        btnFullPlayPause = sheet.findViewById(R.id.btnFullPlayPause);
        btnFullShuffle = sheet.findViewById(R.id.btnFullShuffle);
        btnFullRepeat = sheet.findViewById(R.id.btnFullRepeat);

        ImageButton btnPrev = sheet.findViewById(R.id.btnFullPrev);
        ImageButton btnNext = sheet.findViewById(R.id.btnFullNext);

        btnFullPlayPause.setOnClickListener(v -> togglePlayPause());
        btnPrev.setOnClickListener(v -> {
            if (activeQueueIndex - 1 >= 0) {
                playSongAtActiveIndex(activeQueueIndex - 1);
            } else if (player != null) {
                player.seekTo(0);
            }
        });
        btnNext.setOnClickListener(v -> {
            if (activeQueueIndex + 1 < activeQueue.size()) {
                playSongAtActiveIndex(activeQueueIndex + 1);
            }
        });
        btnFullShuffle.setOnClickListener(v -> player.setShuffleModeEnabled(!player.getShuffleModeEnabled()));
        btnFullRepeat.setOnClickListener(v -> {
            int next = player.getRepeatMode() == Player.REPEAT_MODE_OFF ? Player.REPEAT_MODE_ALL : Player.REPEAT_MODE_OFF;
            player.setRepeatMode(next);
        });

        sbFullProgress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) tvFullElapsed.setText(formatMs(progress));
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) { userSeeking = true; }
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                userSeeking = false;
                if (player != null) player.seekTo(seekBar.getProgress());
            }
        });

        nowPlayingDialog.show();
        syncPlayerUi();
        updateProgressUi();
    }

    private String formatMs(long ms) {
        long totalSec = ms / 1000L;
        long m = totalSec / 60L;
        long s = totalSec % 60L;
        return m + ":" + (s < 10 ? "0" + s : s);
    }

    private void showDiagnosticsDialog(String samplePlaylistId) {
        client.fetchRawDiagnostics(samplePlaylistId, new SubsonicClient.Callback<String>() {
            @Override
            public void onSuccess(String report) {
                new AlertDialog.Builder(MainActivity.this)
                    .setTitle("Diagnóstico API Navidrome")
                    .setMessage(report)
                    .setPositiveButton("Copiar", (d, w) -> {
                        android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("ToustTape Diag", report));
                            Toast.makeText(MainActivity.this, "Copiado al portapapeles", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("Cerrar", null)
                    .show();
            }
            @Override
            public void onError(String message) {
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
            .setTitle("Cerrar sesión")
            .setMessage("¿Quieres desconectar de tu servidor Navidrome?")
            .setPositiveButton("Salir", (d, w) -> {
                if (player != null) player.stop();
                session.clear();
                startActivity(new Intent(this, LoginActivity.class));
                finish();
            })
            .setNegativeButton("Cancelar", null)
            .show();
    }
}
