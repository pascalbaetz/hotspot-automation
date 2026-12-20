# Hotspot Automation

Turns the phone's Wi-Fi hotspot on while a chosen Bluetooth device is connected, and off again afterwards.

## Language

**Trigger Device**:
The single bonded Bluetooth device whose connection drives the Automation.
_Avoid_: Selected device, target device, saved device

**Automation**:
The rule that ties the hotspot to the Trigger Device's connection. It is either enabled or paused; pausing keeps the Trigger Device.
_Avoid_: Service, trigger, job

**Session**:
The period from the Trigger Device connecting until it has stayed disconnected for the whole Grace Period. Choosing a different Trigger Device, pausing the Automation or restarting the phone also ends it; a restart of the app process does not.
_Avoid_: Connection, trip

**Grace Period**:
The 30 seconds after the Trigger Device disconnects during which a reconnect continues the same Session.
_Avoid_: Timeout, delay, debounce

**Owned Hotspot**:
A hotspot that the Automation turned on and that has been on ever since. Only an Owned Hotspot is turned off when the Session ends.
_Avoid_: Our hotspot, active hotspot

**Release**:
The Automation giving up an Owned Hotspot, either because someone else (the user or Android itself) turned it off, or because the user paused the Automation or chose a different Trigger Device. After a Release, the Automation leaves the hotspot alone until the next Session.
_Avoid_: Reset, disown
