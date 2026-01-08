package ru.nsu.snake.controller;

import java.net.InetAddress;
import java.util.Objects;

public class InetInfo {
    private final InetAddress address;
    private final int port;

    public InetInfo(InetAddress address, int port) {
        this.address = address;
        this.port = port;
    }

    public InetAddress getAddress() {
        return this.address;
    }

    public int getPort() {
        return this.port;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj != null && obj.getClass() == InetInfo.class) {
            InetInfo other = (InetInfo) obj;
            return Objects.equals(this.address, other.address) && this.port == other.port;
        }
        return false;
    }

    @Override
    public int hashCode() {
        return Objects.hash(address, port);
    }
}