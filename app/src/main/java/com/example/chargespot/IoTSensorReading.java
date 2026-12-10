package com.example.chargespot;

public class IoTSensorReading {private final boolean vehicleDetected;
    private final boolean connectorConnected;
    private final boolean faultDetected;

    public IoTSensorReading(
            boolean vehicleDetected,
            boolean connectorConnected,
            boolean faultDetected) {

        this.vehicleDetected = vehicleDetected;
        this.connectorConnected = connectorConnected;
        this.faultDetected = faultDetected;
    }

    public boolean isVehicleDetected() {
        return vehicleDetected;
    }

    public boolean isConnectorConnected() {
        return connectorConnected;
    }

    public boolean isFaultDetected() {
        return faultDetected;
    } }
