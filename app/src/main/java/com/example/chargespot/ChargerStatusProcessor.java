package com.example.chargespot;

public class ChargerStatusProcessor {public String determineStatus(IoTSensorReading reading) {

    if (reading.isFaultDetected()) {
        return "out_of_service";
    }

    if (reading.isVehicleDetected()
            && reading.isConnectorConnected()) {
        return "occupied";
    }

    return "available";
} }
