import json


def load_protocols():
    with open("data/protocols.json", "r", encoding="utf-8") as file:
        return json.load(file)


def get_protocol(disaster_type):
    protocols = load_protocols()

    disaster_type = disaster_type.lower().strip()

    if disaster_type not in protocols:
        return None

    return protocols[disaster_type]