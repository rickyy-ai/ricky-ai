package com.rickyy.voiceassistant;

import android.content.Context;

import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AssistantCommandRouter {

    public interface CommandAction {
        boolean execute();
    }

    public static final class CommandResult {

        private final String successMessage;
        private final String failureMessage;
        private final CommandAction action;

        public CommandResult(
                String successMessage,
                String failureMessage,
                CommandAction action
        ) {
            this.successMessage = successMessage;
            this.failureMessage = failureMessage;
            this.action = action;
        }

        public String getSuccessMessage() {
            return successMessage;
        }

        public String getFailureMessage() {
            return failureMessage;
        }

        public boolean execute() {
            return action != null && action.execute();
        }
    }

    private final AppActionManager appActionManager;

    public AssistantCommandRouter(Context context) {
        appActionManager = new AppActionManager(context);
    }

    public CommandResult resolveCommand(String userCommand) {
        if (userCommand == null
                || userCommand.trim().isEmpty()) {

            return null;
        }

        String command = normalizeCommand(userCommand);

        // -----------------------------------------------------
        // END / CUT CURRENT PHONE CALL
        // -----------------------------------------------------

        if (isHangUpCommand(command)) {
            return new CommandResult(
                    "Ending call",
                    "Call cut avvaledu. Phone-call permission check cheyyi",
                    appActionManager::endCurrentCall
            );
        }

        // -----------------------------------------------------
        // CLOSE CURRENT APP / GO HOME
        // -----------------------------------------------------

        if (isCloseCommand(command)) {
            return new CommandResult(
                    "Closing app",
                    "App close avvaledu",
                    appActionManager::goHome
            );
        }

        // -----------------------------------------------------
        // CALL CONTACT
        // -----------------------------------------------------

        String callContactName = extractCallContactName(command);

        if (callContactName != null) {
            return new CommandResult(
                    "Calling " + capitalizeWords(callContactName),
                    "Call start avvaledu. Contact/phone permission check cheyyi",
                    () -> appActionManager.callContact(callContactName)
            );
        }

        // -----------------------------------------------------
        // DIRECT SMS
        // Examples:
        // Send SMS to Rakesh saying I am coming
        // Rakesh ki SMS send cheai I am coming
        // -----------------------------------------------------

        SmsCommand smsCommand = parseSmsCommand(command);

        if (smsCommand != null) {
            return new CommandResult(
                    "Sending SMS to " + capitalizeWords(smsCommand.contactName),
                    "SMS send avvaledu. Contact/SMS permission check cheyyi",
                    () -> appActionManager.sendSmsToContact(
                            smsCommand.contactName,
                            smsCommand.message
                    )
            );
        }

        // -----------------------------------------------------
        // WHATSAPP MESSAGE
        // Example:
        // Send WhatsApp to Rakesh saying I am coming
        // -----------------------------------------------------

        WhatsAppCommand whatsapp =
                parseWhatsAppCommand(command);

        if (whatsapp != null) {
            return new CommandResult(
                    "Opening WhatsApp chat for "
                            + capitalizeWords(whatsapp.contactName)
                            + ". Message ready, tap send",

                    "Contact dorakaledu or WhatsApp install avvaledu",

                    () -> appActionManager.sendWhatsAppMessage(
                            whatsapp.contactName,
                            whatsapp.message
                    )
            );
        }

        // -----------------------------------------------------
        // ALARM
        // -----------------------------------------------------

        AlarmTime alarmTime = parseAlarmTime(command);

        if (alarmTime != null) {
            String spokenTime =
                    formatTime(alarmTime.hour24, alarmTime.minute);

            return new CommandResult(
                    "Setting alarm for " + spokenTime,
                    "Alarm set avvaledu",
                    () -> appActionManager.setAlarm(
                            alarmTime.hour24,
                            alarmTime.minute,
                            "Rickyy AI Alarm"
                    )
            );
        }

        // -----------------------------------------------------
        // CALENDAR MEETING
        // -----------------------------------------------------

        MeetingTime meetingTime =
                parseMeetingTime(command);

        if (meetingTime != null) {
            return new CommandResult(
                    "Creating meeting",
                    "Meeting create avvaledu",
                    () -> appActionManager.createMeeting(
                            meetingTime.title,
                            meetingTime.startMillis,
                            meetingTime.endMillis
                    )
            );
        }

        // -----------------------------------------------------
        // MUSIC
        // -----------------------------------------------------

        if (command.startsWith("play ")) {
            String searchText = command
                    .substring("play ".length())
                    .trim();

            if (!searchText.isEmpty()) {
                return new CommandResult(
                        "Playing " + searchText,
                        "Music open avvaledu",
                        () -> appActionManager.playMusic(searchText)
                );
            }
        }

        // -----------------------------------------------------
        // FLASHLIGHT
        // -----------------------------------------------------

        if (containsAny(
                command,
                "turn on flashlight",
                "flashlight on",
                "torch on",
                "turn on torch",
                "flash light on"
        )) {
            return new CommandResult(
                    "Turning on flashlight",
                    "Flashlight on avvaledu. Camera permission check cheyyi",
                    () -> appActionManager.setFlashlight(true)
            );
        }

        if (containsAny(
                command,
                "turn off flashlight",
                "flashlight off",
                "torch off",
                "turn off torch",
                "flash light off"
        )) {
            return new CommandResult(
                    "Turning off flashlight",
                    "Flashlight off avvaledu",
                    () -> appActionManager.setFlashlight(false)
            );
        }

        // -----------------------------------------------------
        // SELFIE / CAMERA
        // -----------------------------------------------------

        if (containsAny(
                command,
                "take a selfie",
                "take selfie",
                "selfie theey",
                "selfie teesuko",
                "open selfie camera",
                "selfie camera open"
        )) {
            return new CommandResult(
                    "Opening selfie camera",
                    "Selfie camera open avvaledu",
                    appActionManager::takeSelfie
            );
        }

        if (containsAny(
                command,
                "open camera",
                "camera open"
        )) {
            return new CommandResult(
                    "Opening camera",
                    "Camera open avvaledu",
                    appActionManager::openCamera
            );
        }

        // -----------------------------------------------------
        // NAVIGATION
        // -----------------------------------------------------

        if (command.startsWith("navigate to ")) {
            String destination = command
                    .substring("navigate to ".length())
                    .trim();

            if (!destination.isEmpty()) {
                return new CommandResult(
                        "Navigating to " + destination,
                        "Navigation open avvaledu",
                        () -> appActionManager.navigateTo(destination)
                );
            }
        }

        if (command.startsWith("directions to ")) {
            String destination = command
                    .substring("directions to ".length())
                    .trim();

            if (!destination.isEmpty()) {
                return new CommandResult(
                        "Opening directions to " + destination,
                        "Maps open avvaledu",
                        () -> appActionManager.navigateTo(destination)
                );
            }
        }

        // -----------------------------------------------------
        // BATTERY PERCENTAGE
        // -----------------------------------------------------

        if (containsAny(
                command,
                "battery percentage",
                "battery entha",
                "battery percent",
                "how much battery",
                "battery level"
        )) {
            int battery = appActionManager.getBatteryPercentage();

            if (battery < 0) {
                return new CommandResult(
                        "Checking battery",
                        "Battery percentage teliyaledu",
                        () -> false
                );
            }

            return new CommandResult(
                    "Battery is at " + battery + " percent",
                    "Battery percentage teliyaledu",
                    () -> true
            );
        }

        // -----------------------------------------------------
        // SET VOLUME PERCENTAGE
        // -----------------------------------------------------

        Integer volumePercentage =
                parseVolumePercentage(command);

        if (volumePercentage != null) {
            int percentage = volumePercentage;

            return new CommandResult(
                    "Setting volume to " + percentage + " percent",
                    "Volume change avvaledu",
                    () -> appActionManager
                            .setMediaVolumePercentage(percentage)
            );
        }

        if (containsAny(
                command,
                "increase volume",
                "volume up",
                "raise volume"
        )) {
            return new CommandResult(
                    "Increasing volume",
                    "Volume increase avvaledu",
                    appActionManager::increaseMediaVolume
            );
        }

        if (containsAny(
                command,
                "decrease volume",
                "volume down",
                "lower volume"
        )) {
            return new CommandResult(
                    "Decreasing volume",
                    "Volume decrease avvaledu",
                    appActionManager::decreaseMediaVolume
            );
        }

        // -----------------------------------------------------
        // WI-FI
        // -----------------------------------------------------

        if (containsAny(
                command,
                "turn on wifi",
                "turn off wifi",
                "wifi on",
                "wifi off",
                "open wifi",
                "wifi settings"
        )) {
            return new CommandResult(
                    "Opening Wi-Fi controls",
                    "Wi-Fi controls open avvaledu",
                    appActionManager::openWifiControls
            );
        }

        // -----------------------------------------------------
        // BLUETOOTH
        // -----------------------------------------------------

        if (containsAny(
                command,
                "turn on bluetooth",
                "bluetooth on",
                "enable bluetooth"
        )) {
            return new CommandResult(
                    "Requesting Bluetooth",
                    "Bluetooth enable screen open avvaledu",
                    appActionManager::requestBluetoothOn
            );
        }

        if (containsAny(
                command,
                "turn off bluetooth",
                "bluetooth off",
                "open bluetooth",
                "bluetooth settings"
        )) {
            return new CommandResult(
                    "Opening Bluetooth settings",
                    "Bluetooth settings open avvaledu",
                    appActionManager::openBluetoothSettings
            );
        }

        // -----------------------------------------------------
        // KNOWN APPS
        // -----------------------------------------------------

        if (containsAny(command, "open whatsapp", "whatsapp open")) {
            return new CommandResult(
                    "Opening WhatsApp",
                    "WhatsApp install avvaledu",
                    () -> {
                        boolean opened = appActionManager.openApp(
                                AppPackages.WHATSAPP
                        );

                        if (!opened) {
                            opened = appActionManager.openApp(
                                    AppPackages.WHATSAPP_BUSINESS
                            );
                        }

                        return opened;
                    }
            );
        }

        if (containsAny(command, "open youtube", "youtube open")) {
            return new CommandResult(
                    "Opening YouTube",
                    "YouTube open avvaledu",
                    () -> appActionManager.openApp(
                            AppPackages.YOUTUBE
                    )
            );
        }

        if (containsAny(command, "open instagram", "instagram open")) {
            return new CommandResult(
                    "Opening Instagram",
                    "Instagram open avvaledu",
                    () -> appActionManager.openApp(
                            AppPackages.INSTAGRAM
                    )
            );
        }

        if (containsAny(command, "open chrome", "chrome open")) {
            return new CommandResult(
                    "Opening Chrome",
                    "Chrome open avvaledu",
                    () -> appActionManager.openApp(
                            AppPackages.CHROME
                    )
            );
        }

        if (containsAny(
                command,
                "open gallery",
                "gallery open",
                "open photos",
                "photos open"
        )) {
            return new CommandResult(
                    "Opening gallery",
                    "Gallery open avvaledu",
                    appActionManager::openGallery
            );
        }

        if (containsAny(command, "open settings", "settings open")) {
            return new CommandResult(
                    "Opening settings",
                    "Settings open avvaledu",
                    appActionManager::openSettings
            );
        }

        if (containsAny(
                command,
                "open play store",
                "play store open",
                "open playstore"
        )) {
            return new CommandResult(
                    "Opening Play Store",
                    "Play Store open avvaledu",
                    appActionManager::openPlayStore
            );
        }

        // -----------------------------------------------------
        // OPEN ANY INSTALLED APP
        // Must remain after all other "open" commands.
        // -----------------------------------------------------

        String appName = extractGenericAppName(command);

        if (appName != null) {
            return new CommandResult(
                    "Opening " + capitalizeWords(appName),
                    capitalizeWords(appName)
                            + " app dorakaledu",
                    () -> appActionManager
                            .openInstalledAppByName(appName)
            );
        }

        return null;
    }

    private WhatsAppCommand parseWhatsAppCommand(String command) {
        Pattern[] patterns = new Pattern[]{
                Pattern.compile(
                        "^(?:send\\s+)?whatsapp\\s+(?:message\\s+)?to\\s+"
                                + "(.+?)\\s+(?:saying|say|message|text)\\s+(.+)$"
                ),
                Pattern.compile(
                        "^(.+?)\\s+ki\\s+whatsapp(?:\\s+lo)?\\s+"
                                + "(.+?)\\s+(?:ani\\s+)?(?:send\\s+)?"
                                + "(?:cheai|cheyyi|chey|cheyi)$"
                ),
                Pattern.compile(
                        "^whatsapp(?:\\s+lo)?\\s+(.+?)\\s+ki\\s+"
                                + "(.+?)(?:\\s+ani)?(?:\\s+send)?"
                                + "(?:\\s+(?:cheai|cheyyi|chey|cheyi))?$"
                ),
                Pattern.compile(
                        "^(.+?)\\s+ki\\s+(.+?)\\s+(?:ani\\s+)?"
                                + "whatsapp(?:\\s+lo)?(?:\\s+send)?"
                                + "(?:\\s+(?:cheai|cheyyi|chey|cheyi))?$"
                )
        };

        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(command);

            if (matcher.matches()) {
                String contact = matcher.group(1).trim();
                String message = matcher.group(2).trim();

                if (!contact.isEmpty() && !message.isEmpty()) {
                    return new WhatsAppCommand(contact, message);
                }
            }
        }

        return null;
    }

    private AlarmTime parseAlarmTime(String command) {
        if (!containsAny(
                command,
                "set alarm",
                "create alarm",
                "alarm for"
        )) {
            return null;
        }

        Pattern pattern = Pattern.compile(
                "(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?"
        );

        Matcher matcher = pattern.matcher(command);

        if (!matcher.find()) {
            return null;
        }

        int hour = Integer.parseInt(matcher.group(1));
        int minute = matcher.group(2) == null
                ? 0
                : Integer.parseInt(matcher.group(2));

        String amPm = matcher.group(3);

        if (minute < 0 || minute > 59) {
            return null;
        }

        if (amPm != null) {
            if (hour < 1 || hour > 12) {
                return null;
            }

            if ("pm".equals(amPm) && hour != 12) {
                hour += 12;
            }

            if ("am".equals(amPm) && hour == 12) {
                hour = 0;
            }
        } else {
            if (hour < 0 || hour > 23) {
                return null;
            }

            /*
             * Natural assumption:
             * "Set alarm for 6" means 6 AM.
             */
        }

        return new AlarmTime(hour, minute);
    }

    private MeetingTime parseMeetingTime(String command) {
        if (!containsAny(
                command,
                "create meeting",
                "schedule meeting",
                "add meeting"
        )) {
            return null;
        }

        Pattern timePattern = Pattern.compile(
                "(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?"
        );

        Matcher matcher = timePattern.matcher(command);

        if (!matcher.find()) {
            return null;
        }

        int hour = Integer.parseInt(matcher.group(1));
        int minute = matcher.group(2) == null
                ? 0
                : Integer.parseInt(matcher.group(2));

        String amPm = matcher.group(3);

        if (amPm != null) {
            if (hour < 1 || hour > 12) {
                return null;
            }

            if ("pm".equals(amPm) && hour != 12) {
                hour += 12;
            }

            if ("am".equals(amPm) && hour == 12) {
                hour = 0;
            }
        } else if (hour >= 1 && hour <= 7) {
            /*
             * Meeting at 1–7 without AM/PM:
             * assume afternoon.
             */
            hour += 12;
        }

        if (hour < 0 || hour > 23
                || minute < 0 || minute > 59) {

            return null;
        }

        Calendar start = Calendar.getInstance();

        if (command.contains("tomorrow")) {
            start.add(Calendar.DAY_OF_YEAR, 1);
        }

        start.set(Calendar.HOUR_OF_DAY, hour);
        start.set(Calendar.MINUTE, minute);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);

        Calendar end = (Calendar) start.clone();
        end.add(Calendar.HOUR_OF_DAY, 1);

        String title = "Meeting";

        return new MeetingTime(
                title,
                start.getTimeInMillis(),
                end.getTimeInMillis()
        );
    }

    private Integer parseVolumePercentage(String command) {
        if (!command.contains("volume")) {
            return null;
        }

        Pattern pattern = Pattern.compile(
                "(?:volume\\s+(?:to\\s+)?)"
                        + "(\\d{1,3})"
                        + "(?:\\s*(?:percent|%))?"
        );

        Matcher matcher = pattern.matcher(command);

        if (!matcher.find()) {
            Pattern secondPattern = Pattern.compile(
                    "(?:increase|set|change)\\s+volume\\s+to\\s+"
                            + "(\\d{1,3})"
            );

            matcher = secondPattern.matcher(command);

            if (!matcher.find()) {
                return null;
            }
        }

        int percentage = Integer.parseInt(matcher.group(1));

        if (percentage < 0 || percentage > 100) {
            return null;
        }

        return percentage;
    }

    private String extractCallContactName(String command) {
        String contact = null;

        if (command.matches("^call\\s+(?:cheai|cheyyi|chey|cheyi)\\s+.+$")) {
            contact = command.replaceFirst(
                    "^call\\s+(?:cheai|cheyyi|chey|cheyi)\\s+",
                    ""
            ).trim();
        } else if (command.startsWith("call ")) {
            contact = command.substring("call ".length()).trim();
        } else if (command.startsWith("make a call to ")) {
            contact = command.substring("make a call to ".length()).trim();
        } else {
            Matcher matcher = Pattern.compile(
                    "^(.+?)\\s+(?:ki\\s+)?call(?:\\s+(?:cheai|cheyyi|chey|cheyi))?$"
            ).matcher(command);

            if (matcher.matches()) {
                contact = matcher.group(1).trim();
            } else {
                matcher = Pattern.compile(
                        "^(?:call\\s+)?(?:cheai|cheyyi|chey|cheyi)\\s+(.+)$"
                ).matcher(command);

                if (matcher.matches()) {
                    contact = matcher.group(1).trim();
                }
            }
        }

        if (contact == null || contact.isEmpty()) {
            return null;
        }

        return contact
                .replace(" cheai", "")
                .replace(" cheyyi", "")
                .replace(" cheyi", "")
                .replace(" chey", "")
                .replace(" ki", "")
                .trim();
    }

    private SmsCommand parseSmsCommand(String command) {
        Pattern[] patterns = new Pattern[]{
                Pattern.compile(
                        "^(?:send\\s+)?(?:sms|text|message)\\s+(?:to\\s+)?"
                                + "(.+?)\\s+(?:saying|say|message|text)\\s+(.+)$"
                ),
                Pattern.compile(
                        "^(.+?)\\s+ki\\s+(?:sms|message|text)"
                                + "(?:\\s+send)?\\s+(?:cheai|cheyyi|chey|cheyi)\\s+(.+)$"
                ),
                Pattern.compile(
                        "^(.+?)\\s+ki\\s+(.+?)\\s+(?:ani\\s+)?"
                                + "(?:sms|message|text)(?:\\s+send)?"
                                + "(?:\\s+(?:cheai|cheyyi|chey|cheyi))?$"
                ),
                Pattern.compile(
                        "^(?:sms|message|text)\\s+(.+?)\\s+ki\\s+"
                                + "(.+?)(?:\\s+ani)?(?:\\s+send)?"
                                + "(?:\\s+(?:cheai|cheyyi|chey|cheyi))?$"
                )
        };

        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(command);

            if (matcher.matches()) {
                String contact = matcher.group(1).trim();
                String message = matcher.group(2).trim();

                if (!contact.isEmpty() && !message.isEmpty()) {
                    return new SmsCommand(contact, message);
                }
            }
        }

        return null;
    }

    private boolean isHangUpCommand(String command) {
        return containsAny(
                command,
                "cut call",
                "call cut",
                "call cut cheai",
                "call cut cheyyi",
                "call cut chey",
                "call cut cheyi",
                "phone cut",
                "phone cut cheai",
                "phone cut cheyyi",
                "end call",
                "end the call",
                "hang up",
                "hangup",
                "disconnect call"
        );
    }

    private String extractGenericAppName(String command) {
        Pattern[] patterns = new Pattern[]{
                Pattern.compile(
                        "^(?:open\\s+)?(?:cheai|cheyyi|chey|cheyi)\\s+(.+?)(?:\\s+app)?$"
                ),
                Pattern.compile(
                        "^(.+?)(?:\\s+app)?\\s+ni\\s+open"
                                + "(?:\\s+(?:cheai|cheyyi|chey|cheyi))?$"
                ),
                Pattern.compile(
                        "^(?:open|launch|start)\\s+(.+?)(?:\\s+app)?"
                                + "(?:\\s+(?:cheai|cheyyi|chey|cheyi))?$"
                ),
                Pattern.compile(
                        "^(.+?)(?:\\s+app)?\\s+open"
                                + "(?:\\s+(?:cheai|cheyyi|chey|cheyi))?$"
                )
        };

        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(command);

            if (matcher.matches()) {
                String appName = matcher.group(1).trim();

                appName = appName
                        .replaceAll("\\s+ni$", "")
                        .replaceAll("\\s+app$", "")
                        .trim();

                if (!appName.isEmpty()) {
                    return appName;
                }
            }
        }

        return null;
    }

    private boolean isCloseCommand(String command) {
        return command.startsWith("close ")
                || command.endsWith(" close")
                || command.contains(" close cheai")
                || command.contains(" close cheyyi")
                || command.contains(" close chey")
                || command.startsWith("exit ")
                || command.endsWith(" exit")
                || command.equals("close")
                || command.equals("close app")
                || command.equals("close this app")
                || command.equals("app close")
                || command.equals("app close cheai")
                || command.equals("app close cheyyi")
                || command.equals("go home")
                || command.equals("home");
    }

    private String formatTime(int hour24, int minute) {
        int displayHour = hour24 % 12;

        if (displayHour == 0) {
            displayHour = 12;
        }

        String amPm = hour24 >= 12 ? "PM" : "AM";

        return String.format(
                Locale.ROOT,
                "%d:%02d %s",
                displayHour,
                minute,
                amPm
        );
    }

    private String normalizeCommand(String text) {
        return text
                .toLowerCase(Locale.ROOT)
                .replace("చేయి", "cheai")
                .replace("చెయ్యి", "cheyyi")
                .replace("chei", "cheai")
                .replaceAll("[,.!?]", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private boolean containsAny(
            String command,
            String... values
    ) {
        for (String value : values) {
            if (command.contains(value)) {
                return true;
            }
        }

        return false;
    }

    private String capitalizeWords(String text) {
        String[] words = text.split("\\s+");
        StringBuilder result = new StringBuilder();

        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }

            if (result.length() > 0) {
                result.append(" ");
            }

            result.append(
                    Character.toUpperCase(word.charAt(0))
            );

            if (word.length() > 1) {
                result.append(word.substring(1));
            }
        }

        return result.toString();
    }

    private static final class SmsCommand {
        private final String contactName;
        private final String message;

        private SmsCommand(String contactName, String message) {
            this.contactName = contactName;
            this.message = message;
        }
    }

    private static final class WhatsAppCommand {

        private final String contactName;
        private final String message;

        private WhatsAppCommand(
                String contactName,
                String message
        ) {
            this.contactName = contactName;
            this.message = message;
        }
    }

    private static final class AlarmTime {

        private final int hour24;
        private final int minute;

        private AlarmTime(int hour24, int minute) {
            this.hour24 = hour24;
            this.minute = minute;
        }
    }

    private static final class MeetingTime {

        private final String title;
        private final long startMillis;
        private final long endMillis;

        private MeetingTime(
                String title,
                long startMillis,
                long endMillis
        ) {
            this.title = title;
            this.startMillis = startMillis;
            this.endMillis = endMillis;
        }
    }
}