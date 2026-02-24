package lb;

import common.Message;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class LoadBalancer {

    private static final int LB_PORT = 4000;

    private static final List<Integer> SERVER_PUBLIC_PORTS =
            List.of(5001, 5002, 5003);

    private static final AtomicInteger rr = new AtomicInteger(0);

    public static void main(String[] args) throws Exception {

        System.out.println("[LB] Listening on " + LB_PORT);

        try (ServerSocket ss = new ServerSocket(LB_PORT)) {
            while (true) {

                Socket clientSock = ss.accept();

                Integer handlerPort = findAvailableHandlerPort();

                if (handlerPort == null) {
                    System.out.println("[LB] No servers available!");
                    clientSock.close();
                    continue;
                }

                try (ObjectOutputStream out =
                             new ObjectOutputStream(clientSock.getOutputStream())) {

                    out.writeObject(new Message("REDIRECT", handlerPort));
                    out.flush();
                } finally {
                    clientSock.close();
                }
            }
        }
    }

    private static Integer findAvailableHandlerPort() {

        int size = SERVER_PUBLIC_PORTS.size();

        for (int i = 0; i < size; i++) {

            int idx = Math.floorMod(rr.getAndIncrement(), size);
            int serverPort = SERVER_PUBLIC_PORTS.get(idx);

            try {
                return requestHandlerPort("localhost", serverPort);
            } catch (Exception e) {
                System.out.println("[LB] Server " + serverPort + " DOWN");
            }
        }

        return null;
    }

    private static int requestHandlerPort(String host, int serverPublicPort) throws Exception {

        try (Socket s = new Socket(host, serverPublicPort);
             ObjectInputStream in = new ObjectInputStream(s.getInputStream())) {

            Message m = (Message) in.readObject();

            if (!"REDIRECT".equals(m.getType()))
                throw new RuntimeException("Invalid response");

            return (int) m.getPayload();
        }
    }
}