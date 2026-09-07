import xml.etree.ElementTree as ET


def parse_alert(file_path):
    # Open and read the XML alert
    tree = ET.parse(file_path)
    root = tree.getroot()

    # CAP XML uses a namespace
    namespace = {
        "cap": "urn:oasis:names:tc:emergency:cap:1.2"
    }

    # Find the information section
    info = root.find("cap:info", namespace)

    # Extract information from the alert
    alert = {
        "identifier": root.findtext("cap:identifier", namespaces=namespace),
        "sender": root.findtext("cap:sender", namespaces=namespace),
        "sent": root.findtext("cap:sent", namespaces=namespace),

        "disaster_type": info.findtext(
            "cap:event",
            namespaces=namespace
        ),

        "urgency": info.findtext(
            "cap:urgency",
            namespaces=namespace
        ),

        "severity": info.findtext(
            "cap:severity",
            namespaces=namespace
        ),

        "certainty": info.findtext(
            "cap:certainty",
            namespaces=namespace
        ),

        "effective": info.findtext(
            "cap:effective",
            namespaces=namespace
        ),

        "expires": info.findtext(
            "cap:expires",
            namespaces=namespace
        ),

        "headline": info.findtext(
            "cap:headline",
            namespaces=namespace
        ),

        "description": info.findtext(
            "cap:description",
            namespaces=namespace
        ),

        "instruction": info.findtext(
            "cap:instruction",
            namespaces=namespace
        )
    }

    # Extract affected area
    area = info.find("cap:area", namespace)

    if area is not None:
        alert["area"] = area.findtext(
            "cap:areaDesc",
            namespaces=namespace
        )

        alert["circle"] = area.findtext(
            "cap:circle",
            namespaces=namespace
        )
    else:
        alert["area"] = None
        alert["circle"] = None

    return alert