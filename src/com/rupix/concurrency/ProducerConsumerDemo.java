
package com.rupix.concurrency;

import java.util.LinkedList;
import java.util.Queue;

public class ProducerConsumerDemo {

    private static final Queue<Integer> queue = new LinkedList<>();
    private static final int CAPACITY = 3;

    static class Producer implements Runnable {

        @Override
        public void run() {
            for (int i = 1; i <= 5; i++) {

                synchronized (queue) {

                    while (queue.size() == CAPACITY) {
                        try {
                            System.out.println("Queue full. Producer waiting...");
                            queue.wait();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                    }

                    queue.add(i);
                    System.out.println("Produced: " + i);

                    queue.notifyAll();
                }

                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    static class Consumer implements Runnable {

        @Override
        public void run() {
            for (int i = 1; i <= 5; i++) {

                synchronized (queue) {

                    while (queue.isEmpty()) {
                        try {
                            System.out.println("Queue empty. Consumer waiting...");
                            queue.wait();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                    }

                    int value = queue.remove();
                    System.out.println("Consumed: " + value);

                    queue.notifyAll();
                }

                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    public static void main(String[] args) {

        Thread producer = new Thread(new Producer(), "Producer");
        Thread consumer = new Thread(new Consumer(), "Consumer");

        producer.start();
        consumer.start();
    }
}
