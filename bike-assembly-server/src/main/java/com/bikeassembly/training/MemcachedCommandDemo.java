package com.bikeassembly.training;

import net.spy.memcached.MemcachedClient;

import java.net.InetSocketAddress;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Reproducible Memcached text-protocol operations for the training stack. */
public final class MemcachedCommandDemo {
    private MemcachedCommandDemo() { }

    public static void main(String[] args) throws Exception {
        if (args.length >= 4 && "delete-key".equals(args[0])) {
            String targetHost = args[1];
            int targetPort = Integer.parseInt(args[2]);
            MemcachedClient cache = new MemcachedClient(new InetSocketAddress(targetHost, targetPort));
            try {
                boolean deleted = cache.delete(args[3]).get(5, TimeUnit.SECONDS);
                System.out.println("delete " + args[3] + " => " + (deleted ? "DELETED" : "NOT_FOUND"));
            } finally {
                cache.shutdown(1, TimeUnit.SECONDS);
            }
            return;
        }
        String host = args.length > 0 ? args[0] : "memcached";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 11211;
        String key = "mes:training:command-demo:" + UUID.randomUUID().toString().replace("-", "");
        MemcachedClient client = new MemcachedClient(new InetSocketAddress(host, port));
        try {
            boolean set = client.set(key, 60, "hello-mes").get(5, TimeUnit.SECONDS);
            System.out.println("set " + key + " => " + (set ? "STORED" : "NOT_STORED"));
            Object initial = client.get(key);
            System.out.println("get " + key + " => " + initial);
            boolean addExisting = client.add(key, 60, "first").get(5, TimeUnit.SECONDS);
            System.out.println("add existing key => " + (addExisting ? "STORED" : "NOT_STORED"));
            boolean deleted = client.delete(key).get(5, TimeUnit.SECONDS);
            System.out.println("delete " + key + " => " + (deleted ? "DELETED" : "NOT_FOUND"));
            boolean firstAdd = client.add(key, 60, "first").get(5, TimeUnit.SECONDS);
            boolean duplicateAdd = client.add(key, 60, "second").get(5, TimeUnit.SECONDS);
            System.out.println("add after delete => " + (firstAdd ? "STORED" : "NOT_STORED"));
            System.out.println("add duplicate key => " + (duplicateAdd ? "STORED" : "NOT_STORED"));
            deleted = client.delete(key).get(5, TimeUnit.SECONDS);
            System.out.println("delete " + key + " => " + (deleted ? "DELETED" : "NOT_FOUND"));
            System.out.println("get after delete => " + client.get(key));
            if (!set || !"hello-mes".equals(initial)) {
                throw new IllegalStateException("Unexpected Memcached command result");
            }
            if (addExisting || !firstAdd || duplicateAdd || !deleted || client.get(key) != null) {
                throw new IllegalStateException("Expected add-on-existing=NOT_STORED and delete=empty");
            }
        } finally {
            client.shutdown(1, TimeUnit.SECONDS);
        }
    }
}
