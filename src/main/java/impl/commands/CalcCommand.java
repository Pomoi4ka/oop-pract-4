package impl.commands;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.request.BaseRequest;
import com.pengrad.telegrambot.request.SendMessage;

public class CalcCommand implements CommandExecutor {
    private interface Expr {
        public int eval();
    }

    private class Number implements Expr {
        private final int value;

        public Number(int value) {
            this.value = value;
        }

        @Override
        public int eval() { return value; }
    }

    private class BinOp implements Expr {
        private final char op;
        private final Expr lhs;
        private final Expr rhs;

        public BinOp(char op, Expr lhs, Expr rhs) {
            this.op = op;
            this.lhs = lhs;
            this.rhs = rhs;
        }

        @Override
        public int eval() {
            switch (op) {
                case '+': return lhs.eval() + rhs.eval();
                case '-': return lhs.eval() - rhs.eval();
                case '*': return lhs.eval() * rhs.eval();
            }
            return -404;
        }
    }

    private class ParserException extends Exception {
        public ParserException(String message) {
            super(message);
        }

        public ParserException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private class Parser {
        private String content;
        private int pos;

        public Parser(String content) {
            this.content = content;
            this.pos = 0;
        }

        private int operatorPrecedence(char x) throws ParserException {
            switch (x) {
                case '+': return 0;
                case '-': return 0;
                case '*': return 1;
            }
            throw new ParserException("не известный оператор '" + x + "'");
        }

        private void trim() {
            while (pos < content.length() && Character.isWhitespace(content.charAt(pos)))
                pos++;
        }

        private Expr parsePrimary() throws ParserException {
            trim();
            if (pos == content.length())
                throw new ParserException("не хватает первичного выражения");
            char c = content.charAt(pos);

            switch (c) {
                case '(':
                    pos++;
                    Expr expr = parseBinop(-1);
                    if (pos == content.length() || content.charAt(pos++) != ')')
                        throw new ParserException("не закрытая скобка");
                    return expr;
            }

            if (Character.isDigit(c)) {
                int number = 0;
                while (pos < content.length() && Character.isDigit(content.charAt(pos))) {
                    number = number*10 + (int)content.charAt(pos) - (int)'0';
                    pos++;
                }
                return new Number(number);
            }

            throw new ParserException("не известный токен с \"" + content.substring(pos) + "\"");
        }

        private Expr parseBinop(int precedenceClimbingValue) throws ParserException {
            Expr lhs = parsePrimary();
            trim();
            while (pos < content.length()) {
                trim();
                char op = content.charAt(pos);
                if (op == ')') break;
                int opPrecedence = operatorPrecedence(op);
                if (opPrecedence <= precedenceClimbingValue) break;
                pos++;
                lhs = new BinOp(op, lhs, parseBinop(opPrecedence));
            }
            return lhs;
        }

        public Expr parse() throws ParserException {
            return parseBinop(-1);
        }
    }

    @Override
    public List<? extends BaseRequest<?, ?>> run(Message msg) throws CommandException {
        long chatId = msg.chat().id();
        String text = msg.text();
        int sep = text.indexOf(' ');
        if (sep < 0)
            return List.of(new SendMessage(chatId, "syntax: " + text + " expr"));
        Parser parser = new Parser(text.substring(sep));

        try {
            return List.of(new SendMessage(chatId, "=> " + parser.parse().eval()));
        } catch (ParserException e) {
            throw new CommandException("ошибка команды", e);
        }
    }
}
