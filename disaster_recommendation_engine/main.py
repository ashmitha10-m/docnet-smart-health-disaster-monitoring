from src.alert_parser import parse_alert
from src.protocol_manager import get_protocol


alert = parse_alert("data/test_alert.xml")

disaster_type = alert["disaster_type"]

protocol = get_protocol(disaster_type)


print("ALERT")
print("-----")
print("Disaster:", disaster_type)
print("Severity:", alert["severity"])
print("Urgency:", alert["urgency"])
print("Area:", alert["area"])


print("\nOFFICIAL PROTOCOL")
print("-----------------")

if protocol is not None:

    for instruction in protocol["during"]:
        print("-", instruction)

else:
    print("No protocol found for this disaster.")