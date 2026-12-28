# Hotspot Automation

Turns the phone's Wi-Fi hotspot on while a chosen Bluetooth device is connected, and off again afterwards.

## Language

**Trigger Device**:
A bonded Bluetooth device that the user has chosen to drive the Automation with its connection. The app remembers every one chosen so far, but at most one is active; "the Trigger Device" always means the active one.
_Avoid_: Selected device, target device, saved device

**Automation**:
The rule that ties the hotspot to the Trigger Device's connection. It is either enabled or paused; pausing keeps the Trigger Device.
_Avoid_: Service, trigger, job

**Session**:
The period from the Trigger Device connecting until it has stayed disconnected for the whole Grace Period. Choosing a different Trigger Device, pausing the Automation or restarting the phone also ends it; a restart of the app process does not.
_Avoid_: Connection, trip

**Session History**:
The ended Sessions that the app remembers, each with its Trigger Device and whether the Automation managed to switch the hotspot. A running Session is not part of it.
_Avoid_: Log, trips, drive log

**Grace Period**:
The 30 seconds after the Trigger Device disconnects during which a reconnect continues the same Session.
_Avoid_: Timeout, delay, debounce

**Owned Hotspot**:
A hotspot that the Automation turned on and that has been on ever since. Only an Owned Hotspot is turned off when the Session ends.
_Avoid_: Our hotspot, active hotspot

**Release**:
The Automation giving up an Owned Hotspot, either because someone else (the user or Android itself) turned it off, or because the user paused the Automation or chose a different Trigger Device. After a Release, the Automation leaves the hotspot alone until the next Session. Not to be confused with a GitHub-Release, a published version of the app.
_Avoid_: Reset, disown

**Prerequisite**:
Something the Automation needs in order to work, and that the app can check at any time: the accessibility service is enabled, the Bluetooth permission is granted, and a Trigger Device is chosen and still paired. Whether the hotspot tile is among the active Quick Settings tiles only shows when they are open, so a failed switch reports it instead. While one is missing, the Trigger Device connecting starts no Session but reports the missing ones.
_Avoid_: Requirement, precondition, setup step

**Test**:
A trial run, started by the user, of switching the hotspot, to see whether that still works: after 10 seconds it switches the hotspot to the opposite state and back. It is not a Session and never creates an Owned Hotspot. A Session takes precedence: the Trigger Device connecting cancels a Test that has not begun, or waits until a running one has restored the hotspot.
_Avoid_: Self-test, dry run, check

**Reminder**:
A recurring task that the user has written down and marks as done themselves, such as charging the car to 100%. It is open until it is done for the current Period; a Period that passes without it lapses. It works even while the Automation is paused.
_Avoid_: Task, to-do, alarm, hint

**Period**:
One or more calendar weeks, months or years in a row in which a Reminder has to be done once. The first one begins with the calendar week, month or year in which the user creates the Reminder or changes how often it repeats, and the others join on without gaps, whenever the Reminder is done. When a new one begins, the Reminder is open again.
_Avoid_: Interval, cycle, frequency

**Moment**:
When on a day a Reminder notifies the user: when the Trigger Device connects, when it has stayed disconnected for 30 seconds, or at a set time. A Moment does not depend on a Session.
_Avoid_: Trigger, event, schedule

**Reminder Window**:
The last days of a Period, up to all of it, in which an open Reminder notifies the user, at most once a day. On the last day it does so even if the Trigger Device never connects or disconnects.
_Avoid_: Lead time, deadline, minimum gap
