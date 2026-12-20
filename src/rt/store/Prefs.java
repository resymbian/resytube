package rt.store;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.Vector;

import javax.microedition.rms.RecordStore;

/** Settings and recent searches, kept in one small record. */
public final class Prefs
{
    public static final int SOUND_ORIGINAL = 0;
    public static final int SOUND_SPEAKER = 1;
    private static final String STORE = "rt";
    private static final int MAX_RECENT = 8;

    public String server = "";
    public int sound = SOUND_ORIGINAL;
    public boolean covers = true;
    public boolean repeat = false;
    public int volume = 70;
    public boolean light = false;
    public final Vector recent = new Vector();

    public void load()
    {
        try
        {
            RecordStore rs = RecordStore.openRecordStore(STORE, true);
            try
            {
                if (rs.getNumRecords() < 1) { return; }
                DataInputStream in = new DataInputStream(new ByteArrayInputStream(rs.getRecord(1)));
                int version = in.readUnsignedByte();
                server = in.readUTF();
                sound = in.readUnsignedByte();
                covers = in.readBoolean();
                repeat = in.readBoolean();
                volume = in.readUnsignedByte();
                int n = in.readUnsignedByte();
                recent.removeAllElements();
                for (int i = 0; i < n && i < MAX_RECENT; i++) { recent.addElement(in.readUTF()); }
                if (version >= 2) { light = in.readBoolean(); }
                if (version < 1) { server = ""; }
            }
            finally { rs.closeRecordStore(); }
        }
        catch (Exception ignored) { }
    }

    public void save()
    {
        try
        {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(256);
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeByte(2);
            out.writeUTF(server);
            out.writeByte(sound);
            out.writeBoolean(covers);
            out.writeBoolean(repeat);
            out.writeByte(volume);
            out.writeByte(recent.size());
            for (int i = 0; i < recent.size(); i++) { out.writeUTF((String) recent.elementAt(i)); }
            out.writeBoolean(light);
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

    /** Newest first, no duplicates, capped. */
    public void remember(String query)
    {
        String q = query.trim();
        if (q.length() == 0) { return; }
        for (int i = recent.size() - 1; i >= 0; i--)
        {
            if (((String) recent.elementAt(i)).equalsIgnoreCase(q)) { recent.removeElementAt(i); }
        }
        recent.insertElementAt(q, 0);
        while (recent.size() > MAX_RECENT) { recent.removeElementAt(recent.size() - 1); }
        save();
    }
}
