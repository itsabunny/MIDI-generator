import javax.sound.midi.*;
import javax.swing.*;
import java.awt.*;
import java.io.File;

public class MidiGenerator {
    
    private JFrame frame;
    private JComboBox<String> scaleCombo;
    private JSpinner tempoSpinner;
    private JSpinner durationSpinner;
    private JTextArea logArea;
    
    private static final String[] SCALES = {"C Major", "A Minor", "G Major", "E Minor", "F Major", "D Minor"};
    
    // Noter för olika skalor (MIDI note numbers)
    private static final int[][] SCALE_NOTES = {
        {60, 62, 64, 65, 67, 69, 71, 72}, // C Major
        {57, 59, 60, 62, 64, 65, 67, 69}, // A Minor
        {55, 57, 59, 60, 62, 64, 66, 67}, // G Major
        {52, 54, 55, 57, 59, 60, 62, 64}, // E Minor
        {53, 55, 57, 58, 60, 62, 64, 65}, // F Major
        {50, 52, 53, 55, 57, 58, 60, 62}  // D Minor
    };
    
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MidiGenerator().createGUI());
    }
    
    public void createGUI() {
        frame = new JFrame("MIDI Generator");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(500, 400);
        frame.setLocationRelativeTo(null);
        
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        
        // Kontroller
        JPanel controls = new JPanel(new GridLayout(4, 2, 10, 10));
        
        controls.add(new JLabel("Skala:"));
        scaleCombo = new JComboBox<>(SCALES);
        controls.add(scaleCombo);
        
        controls.add(new JLabel("Tempo (BPM):"));
        tempoSpinner = new JSpinner(new SpinnerNumberModel(120, 60, 200, 10));
        controls.add(tempoSpinner);
        
        controls.add(new JLabel("Längd (takter):"));
        durationSpinner = new JSpinner(new SpinnerNumberModel(4, 1, 16, 1));
        controls.add(durationSpinner);
        
        // Knappar
        JPanel buttonPanel = new JPanel(new FlowLayout());
        
        JButton playBtn = new JButton("Spela");
        playBtn.addActionListener(e -> playMidi());
        buttonPanel.add(playBtn);
        
        JButton saveBtn = new JButton("Spara som fil");
        saveBtn.addActionListener(e -> saveMidi());
        buttonPanel.add(saveBtn);
        
        controls.add(buttonPanel);
        
        panel.add(controls, BorderLayout.NORTH);
        
        // Logg-område
        logArea = new JTextArea(10, 40);
        logArea.setEditable(false);
        JScrollPane scroll = new JScrollPane(logArea);
        scroll.setBorder(BorderFactory.createTitledBorder("Logg"));
        panel.add(scroll, BorderLayout.CENTER);
        
        frame.add(panel);
        frame.setVisible(true);
        
        log("MIDI Generator startad. Välj inställningar och klicka på Spela eller Spara.");
    }
    
    private void playMidi() {
        try {
            Sequence sequence = createSequence();
            
            Sequencer sequencer = MidiSystem.getSequencer();
            sequencer.open();
            sequencer.setSequence(sequence);
            sequencer.start();
            
            log("Spelar upp MIDI...");
            
            // Stäng sequencer när färdig
            new Thread(() -> {
                while (sequencer.isRunning()) {
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
                sequencer.close();
                log("Uppspelning klar.");
            }).start();
            
        } catch (Exception e) {
            log("Fel vid uppspelning: " + e.getMessage());
        }
    }
    
    private void saveMidi() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("melodi.mid"));
        
        if (chooser.showSaveDialog(frame) == JFileChooser.APPROVE_OPTION) {
            try {
                Sequence sequence = createSequence();
                File file = chooser.getSelectedFile();
                if (!file.getName().endsWith(".mid")) {
                    file = new File(file.getAbsolutePath() + ".mid");
                }
                MidiSystem.write(sequence, 1, file);
                log("Sparade till: " + file.getAbsolutePath());
            } catch (Exception e) {
                log("Fel vid sparande: " + e.getMessage());
            }
        }
    }
    
    private Sequence createSequence() throws Exception {
        int tempo = (Integer) tempoSpinner.getValue();
        int measures = (Integer) durationSpinner.getValue();
        int scaleIndex = scaleCombo.getSelectedIndex();
        int[] notes = SCALE_NOTES[scaleIndex];
        
        // 4/4 takt, 120 BPM = 500ms per fjärdedelsnot
        // PPQ = Pulses Per Quarter note
        Sequence sequence = new Sequence(Sequence.PPQ, 480);
        Track track = sequence.createTrack();
        
        // Tempo event
        int mpq = 60000000 / tempo; // Microseconds per quarter note
        MetaMessage tempoMsg = new MetaMessage();
        tempoMsg.setMessage(0x51, new byte[] {
            (byte)((mpq >> 16) & 0xFF),
            (byte)((mpq >> 8) & 0xFF),
            (byte)(mpq & 0xFF)
        }, 3);
        track.add(new MidiEvent(tempoMsg, 0));
        
        // Instrument (piano)
        ShortMessage instrument = new ShortMessage();
        instrument.setMessage(ShortMessage.PROGRAM_CHANGE, 0, 0, 0);
        track.add(new MidiEvent(instrument, 0));
        
        // Generera slumpmässig melodi
        long tick = 0;
        int ticksPerBeat = 480;
        
        for (int m = 0; m < measures; m++) {
            for (int b = 0; b < 4; b++) { // 4 slag per takt
                // 75% chans att spela en not
                if (Math.random() > 0.25) {
                    int note = notes[(int)(Math.random() * notes.length)];
                    int duration = ticksPerBeat; // Fjärdedelsnot
                    
                    // Note on
                    ShortMessage noteOn = new ShortMessage();
                    noteOn.setMessage(ShortMessage.NOTE_ON, 0, note, 100);
                    track.add(new MidiEvent(noteOn, tick));
                    
                    // Note off
                    ShortMessage noteOff = new ShortMessage();
                    noteOff.setMessage(ShortMessage.NOTE_OFF, 0, note, 0);
                    track.add(new MidiEvent(noteOff, tick + duration - 10));
                }
                tick += ticksPerBeat;
            }
        }
        
        // End of track
        MetaMessage end = new MetaMessage();
        end.setMessage(0x2F, new byte[]{}, 0);
        track.add(new MidiEvent(end, tick));
        
        return sequence;
    }
    
    private void log(String message) {
        logArea.append(message + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }
}