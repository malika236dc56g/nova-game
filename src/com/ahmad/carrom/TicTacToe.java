package com.ahmad.carrom;

import java.util.Random;

/** Cross & Dot (tic-tac-toe) rules + computer player. Pure Java, testable. */
public class TicTacToe {
    public static final int EMPTY = 0, CROSS = 1, DOT = 2;
    public static final int[][] LINES = {
            {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
            {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
            {0, 4, 8}, {2, 4, 6}};

    public final int[] board = new int[9];
    public int turn = CROSS;
    public int winner = EMPTY;
    public int[] winLine = null;
    public boolean draw = false;

    public void reset(int starter) {
        for (int i = 0; i < 9; i++) board[i] = EMPTY;
        turn = starter;
        winner = EMPTY;
        winLine = null;
        draw = false;
    }

    public boolean play(int cell) {
        if (cell < 0 || cell > 8 || board[cell] != EMPTY || winner != EMPTY || draw) {
            return false;
        }
        board[cell] = turn;
        int[] line = winningLine(board, turn);
        if (line != null) {
            winner = turn;
            winLine = line;
        } else if (isFull(board)) {
            draw = true;
        } else {
            turn = 3 - turn;
        }
        return true;
    }

    public static int[] winningLine(int[] b, int player) {
        for (int[] line : LINES) {
            if (b[line[0]] == player && b[line[1]] == player && b[line[2]] == player) {
                return line;
            }
        }
        return null;
    }

    public static boolean isFull(int[] b) {
        for (int v : b) if (v == EMPTY) return false;
        return true;
    }

    /**
     * Computer move for {@code player}: minimax, but sometimes plays a
     * random move so a human can actually win sometimes.
     */
    public int computerMove(int player, Random random) {
        int empties = 0;
        for (int v : board) if (v == EMPTY) empties++;
        if (empties == 0) return -1;
        if (random.nextInt(100) < 22) {
            int pick = random.nextInt(empties);
            for (int i = 0; i < 9; i++) {
                if (board[i] == EMPTY && pick-- == 0) return i;
            }
        }
        int bestScore = Integer.MIN_VALUE, bestCell = -1;
        for (int i = 0; i < 9; i++) {
            if (board[i] != EMPTY) continue;
            board[i] = player;
            int score = minimax(board, 3 - player, player, 0);
            board[i] = EMPTY;
            if (score > bestScore) { bestScore = score; bestCell = i; }
        }
        return bestCell;
    }

    private int minimax(int[] b, int toMove, int computer, int depth) {
        if (winningLine(b, computer) != null) return 10 - depth;
        if (winningLine(b, 3 - computer) != null) return depth - 10;
        if (isFull(b)) return 0;
        boolean maximize = toMove == computer;
        int best = maximize ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        for (int i = 0; i < 9; i++) {
            if (b[i] != EMPTY) continue;
            b[i] = toMove;
            int score = minimax(b, 3 - toMove, computer, depth + 1);
            b[i] = EMPTY;
            best = maximize ? Math.max(best, score) : Math.min(best, score);
        }
        return best;
    }
}
