package mg.onemanband;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.media.midi.MidiDevice;
import android.media.midi.MidiDeviceInfo;
import android.media.midi.MidiManager;
import android.media.midi.MidiOutputPort;
import android.media.midi.MidiReceiver;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

/** Pédaliers USB et Bluetooth MIDI (appairés). Signale chaque note ou contrôleur enfoncé. */
public final class MidiPedal {
    public interface Listener { void onControl(String code); }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<MidiDevice> open = new ArrayList<>();
    private final MidiManager manager;
    private final Listener listener;
    private final MidiManager.DeviceCallback plug = new MidiManager.DeviceCallback() {
        @Override public void onDeviceAdded(MidiDeviceInfo info) { connect(info); }
    };

    public MidiPedal(Context c, Listener l) {
        listener = l;
        manager = (MidiManager) c.getSystemService(Context.MIDI_SERVICE);
        if (manager == null) return;
        for (MidiDeviceInfo info : manager.getDevices()) connect(info);
        manager.registerDeviceCallback(plug, ui);
    }

    private void connect(MidiDeviceInfo info) {
        if (info.getOutputPortCount() > 0) manager.openDevice(info, this::attach, ui);
    }

    private void attach(MidiDevice device) {
        if (device == null) return;
        open.add(device);
        MidiOutputPort port = device.openOutputPort(0);
        if (port == null) return;
        port.connect(new MidiReceiver() {
            @Override public void onSend(byte[] d, int offset, int count, long time) {
                for (int i = offset; i + 2 < offset + count; i++) {
                    int status = d[i] & 0xF0;
                    if ((status == 0x90 || status == 0xB0) && d[i + 2] > 0) {
                        String code = (status == 0x90 ? "note" : "cc") + (d[i + 1] & 127);
                        ui.post(() -> listener.onControl(code));
                        i += 2;
                    }
                }
            }
        });
    }

    /** L'autorisation Bluetooth doit déjà être accordée. Renvoie le nombre d'appareils essayés. */
    public int connectBluetooth() {
        if (manager == null) return 0;
        int n = 0;
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) return 0;
            for (BluetoothDevice d : adapter.getBondedDevices()) { manager.openBluetoothDevice(d, this::attach, ui); n++; }
        } catch (SecurityException e) { return 0; }
        return n;
    }

    public void close() {
        if (manager == null) return;
        manager.unregisterDeviceCallback(plug);
        for (MidiDevice d : open) try { d.close(); } catch (java.io.IOException ignored) { }
        open.clear();
    }
}
