package rt.app;

import java.util.Vector;

import javax.microedition.lcdui.Command;
import javax.microedition.lcdui.CommandListener;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Displayable;
import javax.microedition.lcdui.TextBox;
import javax.microedition.lcdui.TextField;
import javax.microedition.midlet.MIDlet;

import rt.media.Playback;
import rt.net.S60Tube;
import rt.store.Favorites;
import rt.store.Prefs;
import rt.ui.HomeScreen;
import rt.ui.NowPlayingScreen;
import rt.ui.FavoritesScreen;
import rt.ui.ResultsScreen;
import rt.ui.Screen;
import rt.ui.SettingsScreen;

/** The MIDlet: owns the services and the stack of screens. */
public final class ResyTube extends MIDlet
{
    public static final String VERSION = "0.3.0";

    public final Prefs prefs = new Prefs();
    public final Favorites favorites = new Favorites();
    public S60Tube api;
    public Playback playback;
    private Display display;
    private final Vector stack = new Vector();

    public interface TextResult { void entered(String text); }

    protected void startApp()
    {
        if (display != null) { return; }
        display = Display.getDisplay(this);
        prefs.load();
        rt.ui.Theme.apply(prefs.light);
        favorites.load();
        api = new S60Tube(prefs.server);
        playback = new Playback(api, prefs);
        show(new HomeScreen(this));
    }

    protected void pauseApp() { }

    protected void destroyApp(boolean unconditional)
    {
        if (playback != null) { playback.stop(); }
        prefs.save();
    }

    public void exit()
    {
        destroyApp(true);
        notifyDestroyed();
    }

    // ------------------------------------------------------------ navigation

    private void show(Screen s)
    {
        stack.addElement(s);
        display.setCurrent(s);
    }

    public void push(Screen s) { show(s); }

    public void back()
    {
        if (stack.size() <= 1) { return; }
        stack.removeElementAt(stack.size() - 1);
        display.setCurrent((Displayable) stack.elementAt(stack.size() - 1));
    }

    /** Back to the screen that was on top before a form or alert. */
    private void restore() { display.setCurrent((Displayable) stack.elementAt(stack.size() - 1)); }

    public void openSearch(String query)
    {
        String q = query == null ? "" : query.trim();
        if (q.length() == 0) { return; }
        prefs.remember(q);
        push(new ResultsScreen(this, q));
    }

    /** Plays the song bundled in test builds, so the player can be checked without a network. */
    public void playSample()
    {
        Vector one = new Vector();
        one.addElement(new rt.model.Track(rt.model.Track.SAMPLE, "Test song", "Bundled sample", "0:20", ""));
        playback.playList(one, 0);
        openNowPlaying();
    }

    public void openFavorites() { push(new FavoritesScreen(this)); }

    /** Plays one song on its own, from a search result. */
    public void playOne(rt.model.Track t)
    {
        Vector one = new Vector();
        one.addElement(t);
        playback.playList(one, 0);
        openNowPlaying();
    }

    public void openSettings() { push(new SettingsScreen(this)); }

    public void openNowPlaying()
    {
        if (playback.current() != null) { push(new NowPlayingScreen(this)); }
    }

    /** Ask for a line of text with the phone's own editor. */
    public void askText(String title, String initial, int maxLength, final TextResult done)
    {
        final TextBox box = new TextBox(title, initial == null ? "" : initial, maxLength, TextField.ANY);
        final Command ok = new Command("OK", Command.OK, 1);
        final Command cancel = new Command("Cancel", Command.CANCEL, 2);
        box.addCommand(ok);
        box.addCommand(cancel);
        box.setCommandListener(new CommandListener()
        {
            public void commandAction(Command c, Displayable d)
            {
                restore();
                if (c == ok) { done.entered(box.getString()); }
            }
        });
        display.setCurrent(box);
    }

    public void saveServer(String value)
    {
        prefs.server = value == null ? "" : value.trim();
        api.setServer(prefs.server);
        prefs.save();
    }
}
