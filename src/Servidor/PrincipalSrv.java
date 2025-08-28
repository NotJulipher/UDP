package Servidor;

import Datagrama.MiDatagrama;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Author: Julian Grosso
 */
public class PrincipalSrv extends JFrame {

    private final int PORT = 12345;
    private DatagramSocket serverSocket;
    private Map<String, InetSocketAddress> clientMap = new HashMap<>();
    private int idCounter = 0;
    private volatile boolean running = false;

    /**
     * Creates new form Principal1
     */
    public PrincipalSrv() {
        initComponents();
        this.mensajesTxt.setEditable(false);
    }
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">
    private void initComponents() {
        this.setTitle("Servidor ...");

        bIniciar = new JButton();
        bDetener = new JButton();
        jLabel1 = new JLabel();
        mensajesTxt = new JTextArea();
        jScrollPane1 = new JScrollPane();

        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        getContentPane().setLayout(null);

        bIniciar.setFont(new Font("Segoe UI", 0, 18)); // NOI18N
        bIniciar.setText("INICIAR SERVIDOR");
        bIniciar.addActionListener(evt -> iniciar());
        getContentPane().add(bIniciar);
        bIniciar.setBounds(100, 50, 200, 40);

        bDetener.setFont(new Font("Segoe UI", 0, 18)); // NOI18N
        bDetener.setText("DETENER SERVIDOR");
        bDetener.setEnabled(false);
        bDetener.addActionListener(evt -> detener());
        getContentPane().add(bDetener);
        bDetener.setBounds(310, 50, 200, 40);

        jLabel1.setFont(new Font("Tahoma", 1, 14)); // NOI18N
        jLabel1.setForeground(new Color(204, 0, 0));
        jLabel1.setText("SERVIDOR UDP");
        getContentPane().add(jLabel1);
        jLabel1.setBounds(220, 10, 160, 17);

        mensajesTxt.setColumns(25);
        mensajesTxt.setRows(5);

        jScrollPane1.setViewportView(mensajesTxt);

        getContentPane().add(jScrollPane1);
        jScrollPane1.setBounds(20, 150, 500, 120);

        setSize(new Dimension(570, 320));
        setLocationRelativeTo(null);
    }// </editor-fold>

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        /* Create and display the form */
        java.awt.EventQueue.invokeLater(() -> new PrincipalSrv().setVisible(true));
    }

    public void iniciar(){
        if (running) return;
        running = true;
        bIniciar.setEnabled(false);
        bDetener.setEnabled(true);
        mensajesTxt.append("Servidor UDP iniciado en el puerto " + PORT + "\n");

        new Thread(() -> {
            try {
                serverSocket = new DatagramSocket(PORT);
                byte[] buf = new byte[65535];
                DatagramPacket packet = new DatagramPacket(buf, buf.length);
                while (running) {
                    serverSocket.receive(packet);
                    String msg = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8);
                    InetSocketAddress senderAddr = new InetSocketAddress(packet.getAddress(), packet.getPort());
                    handleServerMessage(msg, senderAddr);
                    packet.setLength(buf.length); // Reset length
                }
            } catch (IOException ex) {
                if (running) {
                    Logger.getLogger(PrincipalSrv.class.getName()).log(Level.SEVERE, null, ex);
                }
            } finally {
                if (serverSocket != null && !serverSocket.isClosed()) {
                    serverSocket.close();
                }
            }
        }).start();
    }

    private void detener() {
        running = false;
        bIniciar.setEnabled(true);
        bDetener.setEnabled(false);
        if (serverSocket != null) {
            serverSocket.close();
        }
        clientMap.clear();
        mensajesTxt.append("Servidor detenido\n");
    }

    private void handleServerMessage(String msg, InetSocketAddress sender) {
        mensajesTxt.append("Mensaje recibido: " + msg + "\n");
        if (msg.equals("REGISTER")) {
            idCounter++;
            String id = "Client_" + idCounter;
            clientMap.put(id, sender);
            sendTo(sender, "ID:" + id);
            broadcastClientList();
            mensajesTxt.append("Cliente conectado: " + id + "\n");
        } else if (msg.equals("DISCONNECT")) {
            String id = getIdByAddr(sender);
            if (id != null) {
                clientMap.remove(id);
                broadcastClientList();
                mensajesTxt.append("Cliente desconectado: " + id + "\n");
            }
        } else if (msg.startsWith("MSG:")) {
            String[] parts = msg.split(":", 3);
            if (parts.length == 3) {
                String rec = parts[1];
                String content = parts[2];
                InetSocketAddress recAddr = clientMap.get(rec);
                if (recAddr != null) {
                    sendTo(recAddr, "De " + getIdByAddr(sender) + ": " + content);
                    sendTo(sender, "Mensaje entregado a " + rec);
                    mensajesTxt.append("Mensaje forwarded de " + getIdByAddr(sender) + " a " + rec + "\n");
                }
            }
        } else if (msg.startsWith("FILE:")) {
            String[] parts = msg.split(":", 4);
            if (parts.length == 4) {
                String rec = parts[1];
                String filename = parts[2];
                String base64 = parts[3];
                InetSocketAddress recAddr = clientMap.get(rec);
                if (recAddr != null) {
                    sendTo(recAddr, "FILE:" + getIdByAddr(sender) + ":" + filename + ":" + base64);
                    sendTo(sender, "Archivo entregado a " + rec);
                    mensajesTxt.append("Archivo forwarded de " + getIdByAddr(sender) + " a " + rec + "\n");
                }
            }
        }
    }

    private String getIdByAddr(InetSocketAddress addr) {
        for (Map.Entry<String, InetSocketAddress> entry : clientMap.entrySet()) {
            if (entry.getValue().equals(addr)) {
                return entry.getKey();
            }
        }
        return null;
    }

    private void sendTo(InetSocketAddress addr, String msg) {
        DatagramPacket packet = MiDatagrama.crearDataG(addr.getHostString(), addr.getPort(), msg);
        try {
            serverSocket.send(packet);
        } catch (IOException ex) {
            Logger.getLogger(PrincipalSrv.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

    private void broadcastClientList() {
        String list = String.join(",", clientMap.keySet());
        for (InetSocketAddress addr : clientMap.values()) {
            sendTo(addr, "CLIENTS:" + list);
        }
    }

    // Variables declaration - do not modify
    private JButton bIniciar;
    private JButton bDetener;
    private JLabel jLabel1;
    private JTextArea mensajesTxt;
    private JScrollPane jScrollPane1;
}
