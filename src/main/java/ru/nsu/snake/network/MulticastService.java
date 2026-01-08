package ru.nsu.snake.network;

import java.net.*;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

public class MulticastService implements Runnable {

    private MulticastSocket socket;
    private final NetworkMain networkMain;
    private InetSocketAddress groupAddress;
    private NetworkInterface selectedInterface;

    private static final int BUFFER_SIZE = 4096;
    private static final String MULTICAST_GROUP = "239.192.0.4";
    private static final int MULTICAST_PORT = 9192;

    private static final String[] WIFI_KEYWORDS = {
            "wi-fi", "wifi", "wireless", "wlan"
    };

    private static final String[] IGNORED_KEYWORDS = {
            "radmin", "hamachi", "virtualbox", "vmware", "vmnet",
            "hyper-v", "docker", "wsl", "virtual", "vpn", "tunnel",
            "tap-windows", "openvpn", "loopback", "bluetooth",
            "teredo", "isatap", "6to4", "miniport", "kernel debug",
            "npcap", "filter", "qos", "wfp"
    };

    public MulticastService(NetworkMain networkMain) {
        this.networkMain = networkMain;

        try {
            this.socket = new MulticastSocket(MULTICAST_PORT);

            selectedInterface = findBestNetworkInterface();

            if (selectedInterface != null) {
                socket.setNetworkInterface(selectedInterface);
                InetAddress ip = getIPv4Address(selectedInterface);
                System.out.println(">>> SELECTED INTERFACE: " + selectedInterface.getDisplayName());
                System.out.println(">>> IP ADDRESS: " + (ip != null ? ip.getHostAddress() : "unknown"));
            } else {
                System.out.println("WARNING: No suitable network interface found!");
            }

            InetAddress group = InetAddress.getByName(MULTICAST_GROUP);
            this.groupAddress = new InetSocketAddress(group, MULTICAST_PORT);

            if (selectedInterface != null) {
                socket.joinGroup(groupAddress, selectedInterface);
            } else {
                socket.joinGroup(group);
            }

            socket.setLoopbackMode(false);
            socket.setTimeToLive(32);

            System.out.println("Joined multicast group " + MULTICAST_GROUP + ":" + MULTICAST_PORT);

        } catch (Exception e) {
            System.out.println("MulticastService init error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private NetworkInterface findBestNetworkInterface() {
        List<NetworkInterface> candidates = new ArrayList<>();

        try {
            System.out.println("\nScanning network interfaces");
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();

            while (interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                String displayName = ni.getDisplayName().toLowerCase();
                String name = ni.getName().toLowerCase();

                if (!ni.isUp()) continue;
                if (ni.isLoopback()) continue;
                if (ni.isVirtual()) continue;
                if (!ni.supportsMulticast()) continue;

                if (shouldIgnore(displayName, name)) continue;

                InetAddress ipv4 = getIPv4Address(ni);
                if (ipv4 == null) continue;

                String ipStr = ipv4.getHostAddress();

                if (isLocalNetworkAddress(ipStr)) {
                    System.out.println("CANDIDATE: " + ni.getDisplayName() + " -> " + ipStr);
                    candidates.add(ni);
                }
            }

            System.out.println("Found " + candidates.size() + " candidate(s)\n");

        } catch (SocketException e) {
            System.out.println("Error scanning interfaces: " + e.getMessage());
        }

        return selectBestCandidate(candidates);
    }

    private boolean shouldIgnore(String displayName, String name) {
        for (String keyword : IGNORED_KEYWORDS) {
            if (displayName.contains(keyword) || name.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean isLocalNetworkAddress(String ip) {
        return ip.startsWith("192.168.") || ip.startsWith("10.") ||
                ip.startsWith("172.16.") || ip.startsWith("172.17.") ||
                ip.startsWith("172.18.") || ip.startsWith("172.19.") ||
                ip.startsWith("172.20.") || ip.startsWith("172.21.") ||
                ip.startsWith("172.22.") || ip.startsWith("172.23.") ||
                ip.startsWith("172.24.") || ip.startsWith("172.25.") ||
                ip.startsWith("172.26.") || ip.startsWith("172.27.") ||
                ip.startsWith("172.28.") || ip.startsWith("172.29.") ||
                ip.startsWith("172.30.") || ip.startsWith("172.31.");
    }

    private InetAddress getIPv4Address(NetworkInterface ni) {
        Enumeration<InetAddress> addresses = ni.getInetAddresses();
        while (addresses.hasMoreElements()) {
            InetAddress addr = addresses.nextElement();
            if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                return addr;
            }
        }
        return null;
    }

    private NetworkInterface selectBestCandidate(List<NetworkInterface> candidates) {
        if (candidates.isEmpty()) {
            return null;
        }

        for (NetworkInterface ni : candidates) {
            String name = ni.getDisplayName().toLowerCase();
            for (String keyword : WIFI_KEYWORDS) {
                if (name.contains(keyword)) {
                    System.out.println("Selected Wi-Fi:  " + ni.getDisplayName());
                    return ni;
                }
            }
        }

        for (NetworkInterface ni : candidates) {
            String name = ni.getDisplayName().toLowerCase();
            if (name.contains("ethernet") || name.contains("eth") ||
                    name.contains("lan") || name.contains("realtek") ||
                    name.contains("gigabit")) {
                System.out.println("Selected Ethernet: " + ni.getDisplayName());
                return ni;
            }
        }

        for (NetworkInterface ni : candidates) {
            String name = ni.getDisplayName().toLowerCase();
            if (name.contains("intel")) {
                System.out.println("Selected Intel: " + ni.getDisplayName());
                return ni;
            }
        }

        NetworkInterface selected = candidates.get(0);
        System.out.println("Selected first available:  " + selected.getDisplayName());
        return selected;
    }

    public NetworkInterface getSelectedInterface() {
        return selectedInterface;
    }

    @Override
    public void run() {
        while (!Thread.currentThread().isInterrupted()) {
            byte[] buffer = new byte[BUFFER_SIZE];
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

            try {
                socket.receive(packet);
                networkMain.readMessage(packet);
            } catch (Exception e) {
                if (!Thread.currentThread().isInterrupted()) {
                    System.out.println("MulticastService error: " + e.getMessage());
                }
            }
        }
    }

    public void close() {
        try {
            if (socket != null && !socket.isClosed()) {
                if (selectedInterface != null) {
                    socket.leaveGroup(groupAddress, selectedInterface);
                }
                socket.close();
            }
        } catch (Exception e) {
            System.out.println("Error closing multicast socket: " + e.getMessage());
        }
    }
}