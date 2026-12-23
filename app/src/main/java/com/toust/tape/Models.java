package com.toust.tape;

public class Models {
    public static class Album {
        public final String id;
        public final String name;
        public final String artist;
        public final String coverArt;
        public final int year;
        public final int songCount;

        public Album(String id, String name, String artist, String coverArt, int year, int songCount) {
            this.id = id;
            this.name = name;
            this.artist = artist;
            this.coverArt = coverArt;
            this.year = year;
            this.songCount = songCount;
        }
    }

    public static class Song {
        public final String id;
        public final String title;
        public final String artist;
        public final String album;
        public final String coverArt;
        public final int durationSec;
        public final int track;

        public Song(String id, String title, String artist, String album, String coverArt, int durationSec, int track) {
            this.id = id;
            this.title = title;
            this.artist = artist;
            this.album = album;
            this.coverArt = coverArt;
            this.durationSec = durationSec;
            this.track = track;
        }

        public String formattedDuration() {
            int mins = durationSec / 60;
            int secs = durationSec % 60;
            return mins + ":" + (secs < 10 ? "0" + secs : secs);
        }
    }

    public static class Playlist {
        public final String id;
        public final String name;
        public final int songCount;
        public final String coverArt;

        public Playlist(String id, String name, int songCount, String coverArt) {
            this.id = id;
            this.name = name;
            this.songCount = songCount;
            this.coverArt = coverArt;
        }
    }

    public static class SearchResult {
        public final java.util.List<Album> albums;
        public final java.util.List<Song> songs;

        public SearchResult(java.util.List<Album> albums, java.util.List<Song> songs) {
            this.albums = albums;
            this.songs = songs;
        }
    }
}
