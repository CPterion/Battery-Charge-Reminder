import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import java.lang.foreign.*;
import static java.lang.foreign.ValueLayout.*;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.*;

// Charge alarm using the Java Foreign Function & Memory API(Java 22+)
public class BatteryChargeReminder {
	static final int LOW_BATTERY = 25;
	static final int FULL_BATTERY = 60;
	static final long CHECK_INTERVAL = 3_000;
	static final long REMINDER_INTERVAL = 45_000;
	static final String LOW_SOUND = "low battery.mp3";
	static final String FULL_SOUND = "battery full.mp3";

	public static void main() throws Exception {
		notifierSetup();
		scheduler.scheduleWithFixedDelay(() -> {
			try {
				checkBattery();
			} catch(Throwable err) {
				err.printStackTrace();
			}
		}, 0, CHECK_INTERVAL, TimeUnit.MILLISECONDS);
	}



	static final ScheduledExecutorService scheduler =
		Executors.newSingleThreadScheduledExecutor();
	static ScheduledFuture<?> lowTimer;
	static ScheduledFuture<?> fullTimer;
	static boolean lowNotified = false;
	static boolean fullNotified = false;

	// Main logic
	static void checkBattery() {
		int[] status = readPowerStatus();
		if(status == null)
			return;
		boolean plugged = status[0] == 1;
		int percent = status[1];

		// Low battery reminder
		if(!plugged && percent <= LOW_BATTERY) {
			if(!lowNotified) {
				notify("Battery is at " + percent + "%. Please plug in the charger.",
					"Battery Low"
				);
				playSound("lowBattery", LOW_SOUND);
				lowTimer = scheduler.scheduleWithFixedDelay(
					BatteryChargeReminder::lowReminder, REMINDER_INTERVAL,
					REMINDER_INTERVAL, TimeUnit.MILLISECONDS
				);
				lowNotified = true;
			}
		} else if(lowNotified) {
			stopSound("lowBattery");
			if(lowTimer != null)
				lowTimer.cancel(false);
			lowNotified = false;
		}

		// Full battery reminder
		if(plugged && percent >= FULL_BATTERY) {
			if(!fullNotified) {
				notify("Battery has reached " + percent + "%. You can unplug the charger.",
					"Battery Charged"
				);
				playSound("fullBattery", FULL_SOUND);
				fullTimer = scheduler.scheduleWithFixedDelay(
					BatteryChargeReminder::fullReminder, REMINDER_INTERVAL,
					REMINDER_INTERVAL, TimeUnit.MILLISECONDS
				);
				fullNotified = true;
			}
		} else if(fullNotified) {
			stopSound("fullBattery");
			if(fullTimer != null)
				fullTimer.cancel(false);
			fullNotified = false;
		}
	}


	// Checks if the computer is plugged in and takes the battery percentage
	static int[] readPowerStatus() {
		try(Arena arena = Arena.ofConfined()) {
			// 1 + 1 + 1 + 1 + 4 + 4 = 12 bytes
			MemorySegment status = arena.allocate(12);
			if((int) BATTERY_STATUS.invokeExact(status) == 0)
				return null;

			// ACLineStatus
			int plugged = Byte.toUnsignedInt(status.get(ValueLayout.JAVA_BYTE, 0)) == 1 ?
				1 : 0;
			// BatteryLifePercent
			int percent = Byte.toUnsignedInt(status.get(ValueLayout.JAVA_BYTE, 2));
			 // Unknown percent
			if(percent == 255)
				return null;

			return new int[] {plugged, percent};
		} catch(Throwable err) {
			throw new RuntimeException(err);
		}
	}
	// DLL function linker
	static final Linker LINKER = Linker.nativeLinker();
	static MethodHandle dllCall(String dll, String function, FunctionDescriptor layout) {
		return LINKER.downcallHandle(
			SymbolLookup.libraryLookup(dll,
			Arena.global()).find(function).orElseThrow(),
			layout
		);
	}
	static final MethodHandle BATTERY_STATUS = dllCall(
		"kernel32.dll", "GetSystemPowerStatus",
		FunctionDescriptor.of(JAVA_INT, ADDRESS)
	);


	// Shows notification reminders if supported
	static TrayIcon notifier;
	static void notify(String text, String title) {
		if(notifier != null)
			notifier.displayMessage(title, text, TrayIcon.MessageType.INFO);
	}

	// Creates system tray with menu
	static void notifierSetup() throws Exception {
		if(!SystemTray.isSupported()) {
			System.err.println("Not supported");
			return;
		}

		PopupMenu menu = new PopupMenu();
		MenuItem exit = new MenuItem("End reminder");
		exit.addActionListener((ev) -> {
			scheduler.shutdownNow();
			stopSound("lowBattery");
			stopSound("fullBattery");
			SystemTray.getSystemTray().remove(notifier);
			System.exit(0);
		});
		menu.add(exit);

		File file = new File("icon.png");
		BufferedImage icon = ImageIO.read(file);

		notifier = new TrayIcon(icon, "Battery Reminder", menu);
		SystemTray.getSystemTray().add(notifier);
	}

	static void playSound(String name, String file) {
		stopSound(name);
		String path = Path.of(file).toAbsolutePath().toString();
		if(player("open \"" + path + "\" type mpegvideo alias " + name) == 0) {
			player("play " + name);
		}
	}
	static void stopSound(String name) {
		player("close " + name);
	}

	static int player(String command) {
		try(Arena arena = Arena.ofConfined()) {
			byte[] stringBytes = (command + "\0").getBytes(StandardCharsets.UTF_16LE);
			MemorySegment cmd = arena.allocate(stringBytes.length);
			cmd.copyFrom(MemorySegment.ofArray(stringBytes));

			return (int) MEDIA_COMMAND.invokeExact(
				cmd, MemorySegment.NULL, 0, MemorySegment.NULL
			);
		} catch(Throwable err) {
			throw new RuntimeException(err);
		}
	}
	static final MethodHandle MEDIA_COMMAND = dllCall(
		"winmm.dll", "mciSendStringW",
		FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT, ADDRESS)
	);

	// Play sound again depending on the battery status
	static void lowReminder() {
		checkBattery();
		if(lowNotified)
			playSound("lowBattery", LOW_SOUND);
	}
	static void fullReminder() {
		checkBattery();
		if(fullNotified)
			playSound("fullBattery", FULL_SOUND);
	}
}