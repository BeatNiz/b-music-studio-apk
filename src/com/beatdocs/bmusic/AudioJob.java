package com.beatdocs.bmusic;

import java.io.InputStream;
import java.util.function.Consumer;

abstract class AudioJob {
    Consumer<String> progress;
    final void progress(String message){if(progress!=null)progress.accept(message);}
    String name;
    long length;

    abstract InputStream open() throws Exception;

    abstract void disconnect();
}
