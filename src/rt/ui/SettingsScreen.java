package rt.ui;

import javax.microedition.lcdui.Graphics;

import rt.app.ResyTube;
import rt.net.S60Tube;
import rt.store.Prefs;

/** A short list of switches; OK or left/right changes the one under the cursor. */
public final class SettingsScreen extends ListScreen
{
    private static final int SOUND = 0;
    private static final int COVERS = 1;
    private static final int REPEAT = 2;
    private static final int LOOK = 3;
    private static final int SERVER = 4;
    private static final int ABOUT = 5;

    private final ResyTube app;

    public SettingsScreen(ResyTube app)
    {
        super("Settings");
        this.app = app;
        left = "Back";
        right = "Change";
    }

    protected int count() { return 6; }

    protected int rowHeight() { return Theme.BODY.getHeight() + Theme.SMALL.getHeight() + 14; }

    private String name(int i)
    {
        switch (i)
        {
            case SOUND: return "Sound";
            case COVERS: return "Cover pictures";
            case REPEAT: return "Repeat list";
            case LOOK: return "Appearance";
            case SERVER: return "Server";
            default: return "About";
        }
    }

    private String value(int i)
    {
        switch (i)
        {
            case SOUND: return app.prefs.sound == Prefs.SOUND_SPEAKER ? "Speaker - made for small speakers" : "Original - as it comes";
            case COVERS: return app.prefs.covers ? "On" : "Off";
            case REPEAT: return app.prefs.repeat ? "On" : "Off";
            case LOOK: return app.prefs.light ? "Light" : "Dark";
            case SERVER: return app.api.server();
            default: return "ResyTube " + ResyTube.VERSION;
        }
    }

    protected void paintRow(Graphics g, int i, int y, boolean focused)
    {
        g.setFont(Theme.BODY);
        g.setColor(Theme.TEXT);
        g.drawString(name(i), 14, y + 5, Graphics.TOP | Graphics.LEFT);
        g.setFont(Theme.SMALL);
        g.setColor(Theme.MUTED);
        g.drawString(Theme.fit(value(i), Theme.SMALL, width - 28), 14, y + 7 + Theme.BODY.getHeight(), Graphics.TOP | Graphics.LEFT);
    }

    protected void onSelect(int i)
    {
        switch (i)
        {
            case SOUND:
                app.prefs.sound = app.prefs.sound == Prefs.SOUND_SPEAKER ? Prefs.SOUND_ORIGINAL : Prefs.SOUND_SPEAKER;
                break;
            case COVERS: app.prefs.covers = !app.prefs.covers; break;
            case REPEAT: app.prefs.repeat = !app.prefs.repeat; break;
            case LOOK: app.prefs.light = !app.prefs.light; Theme.apply(app.prefs.light); break;
            case SERVER:
                app.askText("Server", app.api.server(), 128, new ResyTube.TextResult()
                {
                    public void entered(String text) { app.saveServer(text.length() == 0 ? S60Tube.DEFAULT_SERVER : text); repaint(); }
                });
                return;
            default: return;
        }
        app.prefs.save();
        repaint();
    }

    protected void onSide(int action) { if (selected != SERVER) { onSelect(selected); } }

    protected void onLeft() { app.back(); }

    protected void onRight() { onSelect(selected); }
}
