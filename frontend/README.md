to connect app to the laptop devices 
1) & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" shell am force-stop com.docnet.healthmonitor    (to kill the app runing)
2) & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse --remove-all
   & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8999 tcp:8999
3) to confirm the connection & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse --list
