package com.beatdocs.bmusic;

final class KaraokeTransport extends MediaTransport {
    private final Karaoke owner;
    KaraokeTransport(Karaoke owner){
        super(owner.ui,"Frase anterior","Frase siguiente",()->owner.jump(false),()->owner.skip(-10000),
            owner::togglePlayback,owner::stopPlayback,()->owner.skip(10000),()->owner.jump(true));
        this.owner=owner;
    }
    void update(int pos){
        Studio ui=owner.ui;boolean take=ui.vocal.karaokeTake,ready=ui.e.prepared;
        boolean editing=owner.pending!=null;int cue=pos-owner.delay;
        playing(ui.e.playing);
        describe(previous,editing?R.drawable.media_undo:R.drawable.media_previous,editing?"Corregir última marca":"Frase anterior");
        describe(stop,R.drawable.media_stop,take?"Detener toma":"Detener");
        play.setEnabled(ready&&!take);stop.setEnabled(ready||take);
        previous.setEnabled(ready&&!take&&(editing?!owner.draft.isEmpty():owner.lines.floorKey(cue)!=null));
        next.setEnabled(ready&&!take&&!editing&&owner.lines.higherKey(cue)!=null);
        rewind.setEnabled(ready&&!take);
        forward.setEnabled(ready&&!take);
    }
}
