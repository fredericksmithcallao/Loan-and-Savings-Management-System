package com.scc.ui;

import java.util.Scanner;
import java.util.function.Function;

/** One shared Scanner for the whole program, with safe (non-crashing) readers. */
public class ConsoleInput {

    private final Scanner scanner;

    public ConsoleInput(Scanner scanner) {
        this.scanner = scanner;
    }

    public String readLine(String prompt) {
        System.out.print(prompt);
        if (!scanner.hasNextLine()) throw new IllegalStateException("Input closed");
        return scanner.nextLine().trim();
    }

    /** Keeps asking until something is typed. */
    public String readRequired(String prompt) {
        while (true) {
            String v = readLine(prompt);
            if (!v.isEmpty()) return v;
            System.out.println("This field is required.");
        }
    }

    /** Keeps asking until a whole number is typed (letters and symbols never crash the program). */
    public int readInt(String prompt) {
        while (true) {
            String v = readLine(prompt);
            try {
                return Integer.parseInt(v);
            } catch (NumberFormatException e) {
                System.out.println("Invalid input. Please enter a whole number.");
            }
        }
    }

    public int readIntInRange(String prompt, int min, int max) {
        while (true) {
            int v = readInt(prompt);
            if (v >= min && v <= max) return v;
            System.out.println("Please choose a number from " + min + " to " + max + ".");
        }
    }

    public boolean confirm(String prompt) {
        while (true) {
            String v = readLine(prompt + " (y/n): ").toLowerCase();
            if (v.equals("y") || v.equals("yes")) return true;
            if (v.equals("n") || v.equals("no")) return false;
            System.out.println("Please type y or n.");
        }
    }

    /** Asks until the validator accepts the value (the validator returns null when the value is fine). */
    public String readValid(String prompt, Function<String, String> validator) {
        while (true) {
            String v = readRequired(prompt);
            String error = validator.apply(v);
            if (error == null) return v;
            System.out.println(error);
        }
    }
}
