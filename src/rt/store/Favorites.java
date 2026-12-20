package rt.store;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.Vector;

import javax.microedition.rms.RecordStore;

import rt.model.Track;

/** The songs the user marked by hand, newest first, kept between runs. */
public final class Favorites
{
    private static final String STORE = "rtfav";
    private static final int MAX = 200;

    private final Vector tracks = new Vector();

    public void load()
    {
        try
        {
            RecordStore rs = RecordStore.openRecordStore(STORE, true);
            try
            {
                if (rs.getNumRecords() < 1) { return; }
                DataInputStream in = new DataInputStream(new ByteArrayInputStream(rs.getRecord(1)));
                int n = in.readUnsignedShort();
                tracks.removeAllElements();
                for (int i = 0; i < n; i++)
                {
                    tracks.addElement(new Track(in.readUTF(), in.readUTF(), in.readUTF(), in.readUTF(), ""));
                }
            }
            finally { rs.closeRecordStore(); }
        }
        catch (Exception ignored) { }
    }

    private void save()
    {
        try
        {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(1024);
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeShort(tracks.size());
            for (int i = 0; i < tracks.size(); i++)
            {
                Track t = (Track) tracks.elementAt(i);
                out.writeUTF(t.id);
                out.writeUTF(t.title);
                out.writeUTF(t.channel);
                out.writeUTF(t.duration);
            }
            byte[] data = bytes.toByteArray();
            RecordStore rs = RecordStore.openRecordStore(STORE, true);
            try
            {
                if (rs.getNumRecords() < 1) { rs.addRecord(data, 0, data.length); }
                else { rs.setRecord(1, data, 0, data.length); }
            }
            finally { rs.closeRecordStore(); }
        }
        catch (Exception ignored) { }
    }

    public int size() { return tracks.size(); }

    public Track at(int i) { return (Track) tracks.elementAt(i); }

    public Vector all()
    {
        Vector copy = new Vector(tracks.size());
        for (int i = 0; i < tracks.size(); i++) { copy.addElement(tracks.elementAt(i)); }
        return copy;
    }

    public boolean has(String id) { return indexOf(id) >= 0; }

    private int indexOf(String id)
    {
        for (int i = 0; i < tracks.size(); i++)
        {
            if (((Track) tracks.elementAt(i)).id.equals(id)) { return i; }
        }
        return -1;
    }

    /** Adds the song if it is not there, removes it if it is. Returns true when it is a favourite afterwards. */
    public boolean toggle(Track t)
    {
        int at = indexOf(t.id);
        if (at >= 0) { tracks.removeElementAt(at); save(); return false; }
        tracks.insertElementAt(t, 0);
        while (tracks.size() > MAX) { tracks.removeElementAt(tracks.size() - 1); }
        save();
        return true;
    }

    public void remove(int i)
    {
        if (i >= 0 && i < tracks.size()) { tracks.removeElementAt(i); save(); }
    }

    public void clear() { tracks.removeAllElements(); save(); }
}
