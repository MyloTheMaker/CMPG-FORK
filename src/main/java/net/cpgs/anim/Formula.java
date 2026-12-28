package net.cpgs.anim;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * A keyframe value that is worked out while the game runs, such as "math.sin(q.life_time * 90) * q.speed". This is the
 * Molang of Blockbench, with the values of {@link GunInputs} behind "query." or "q.". Angles are in degrees.
 */
public interface Formula {
   double get();

   static Formula parse(String text) {
      Parser parser = new Parser(text.trim().toLowerCase(Locale.ROOT));
      Formula result = parser.choice();
      parser.expect("");
      return () -> {
         double value = result.get();
         return Double.isNaN(value) || Double.isInfinite(value) ? 0.0 : value;
      };
   }

   final class Parser {
      private static final Random RANDOM = new Random();
      private static final Set<String> UNKNOWN = new HashSet<>();
      private final String text;
      private int at;

      private Parser(String text) {
         this.text = text;
      }

      private boolean take(String symbol) {
         while (this.at < this.text.length() && Character.isWhitespace(this.text.charAt(this.at))) {
            this.at++;
         }

         if (!this.text.startsWith(symbol, this.at)) {
            return false;
         }

         this.at += symbol.length();
         return true;
      }

      /** An empty symbol is the end of the text. */
      private void expect(String symbol) {
         if (!this.take(symbol) || symbol.isEmpty() && this.at < this.text.length()) {
            throw new IllegalArgumentException(
               this.at >= this.text.length() ? "it ends too early" : "\"" + this.text.charAt(this.at) + "\" is not expected at character " + (this.at + 1)
            );
         }
      }

      private static boolean yes(Formula formula) {
         return formula.get() != 0.0;
      }

      Formula choice() {
         Formula test = this.or();
         // Not the "??" of Molang, which has no use here because every value exists.
         if (!this.take("?")) {
            return test;
         }

         Formula first = this.choice();
         if (!this.take(":")) {
            return () -> yes(test) ? first.get() : 0.0;
         }

         Formula second = this.choice();
         return () -> yes(test) ? first.get() : second.get();
      }

      private Formula or() {
         Formula left = this.and();

         while (this.take("||")) {
            Formula a = left;
            Formula b = this.and();
            left = () -> yes(a) || yes(b) ? 1.0 : 0.0;
         }

         return left;
      }

      private Formula and() {
         Formula left = this.equal();

         while (this.take("&&")) {
            Formula a = left;
            Formula b = this.equal();
            left = () -> yes(a) && yes(b) ? 1.0 : 0.0;
         }

         return left;
      }

      private Formula equal() {
         Formula left = this.compare();

         while (true) {
            Formula a = left;
            if (this.take("==")) {
               Formula b = this.compare();
               left = () -> a.get() == b.get() ? 1.0 : 0.0;
            } else if (this.take("!=")) {
               Formula b = this.compare();
               left = () -> a.get() != b.get() ? 1.0 : 0.0;
            } else {
               return left;
            }
         }
      }

      private Formula compare() {
         Formula left = this.sum();

         while (true) {
            Formula a = left;
            if (this.take("<=")) {
               Formula b = this.sum();
               left = () -> a.get() <= b.get() ? 1.0 : 0.0;
            } else if (this.take(">=")) {
               Formula b = this.sum();
               left = () -> a.get() >= b.get() ? 1.0 : 0.0;
            } else if (this.take("<")) {
               Formula b = this.sum();
               left = () -> a.get() < b.get() ? 1.0 : 0.0;
            } else if (this.take(">")) {
               Formula b = this.sum();
               left = () -> a.get() > b.get() ? 1.0 : 0.0;
            } else {
               return left;
            }
         }
      }

      private Formula sum() {
         Formula left = this.product();

         while (true) {
            Formula a = left;
            if (this.take("+")) {
               Formula b = this.product();
               left = () -> a.get() + b.get();
            } else if (this.take("-")) {
               Formula b = this.product();
               left = () -> a.get() - b.get();
            } else {
               return left;
            }
         }
      }

      private Formula product() {
         Formula left = this.sign();

         while (true) {
            Formula a = left;
            if (this.take("*")) {
               Formula b = this.sign();
               left = () -> a.get() * b.get();
            } else if (this.take("/")) {
               Formula b = this.sign();
               left = () -> {
                  double by = b.get();
                  return by == 0.0 ? 0.0 : a.get() / by;
               };
            } else {
               return left;
            }
         }
      }

      private Formula sign() {
         if (this.take("-")) {
            Formula value = this.sign();
            return () -> -value.get();
         } else if (this.take("+")) {
            return this.sign();
         } else if (this.take("!")) {
            Formula value = this.sign();
            return () -> yes(value) ? 0.0 : 1.0;
         } else {
            return this.value();
         }
      }

      private Formula value() {
         if (this.take("(")) {
            Formula inside = this.choice();
            this.expect(")");
            return inside;
         }

         int start = this.at;

         while (this.at < this.text.length() && (Character.isLetterOrDigit(this.text.charAt(this.at)) || "._".indexOf(this.text.charAt(this.at)) >= 0)) {
            this.at++;
         }

         String word = this.text.substring(start, this.at);
         if (word.isEmpty()) {
            this.expect(")");
         }

         if (Character.isDigit(word.charAt(0)) || word.charAt(0) == '.') {
            try {
               double number = Double.parseDouble(word.endsWith("f") ? word.substring(0, word.length() - 1) : word);
               return () -> number;
            } catch (NumberFormatException exception) {
               throw new IllegalArgumentException("\"" + word + "\" is not a number");
            }
         }

         if (word.equals("true") || word.equals("false")) {
            double number = word.equals("true") ? 1.0 : 0.0;
            return () -> number;
         }

         if (word.startsWith("math.")) {
            return this.function(word.substring(5));
         }

         if (word.startsWith("q.") || word.startsWith("query.")) {
            String name = word.substring(word.indexOf('.') + 1);
            Formula input = GunInputs.find(name);
            if (input == null) {
               if (UNKNOWN.add(name)) {
                  System.err.println("[CPGS] This version knows no value \"q." + name + "\" for gun animations. It counts as 0");
               }

               return () -> 0.0;
            }

            return input;
         }

         throw new IllegalArgumentException("\"" + word + "\" is unknown. Values start with q. and functions with math.");
      }

      private Formula function(String name) {
         List<Formula> list = new ArrayList<>();
         if (this.take("(") && !this.take(")")) {
            do {
               list.add(this.choice());
            } while (this.take(","));

            this.expect(")");
         }

         Formula[] in = list.toArray(new Formula[0]);
         switch (name) {
            case "pi":
               return () -> Math.PI;
            case "abs":
               return need(name, in, 1, () -> Math.abs(in[0].get()));
            case "acos":
               return need(name, in, 1, () -> Math.toDegrees(Math.acos(in[0].get())));
            case "asin":
               return need(name, in, 1, () -> Math.toDegrees(Math.asin(in[0].get())));
            case "atan":
               return need(name, in, 1, () -> Math.toDegrees(Math.atan(in[0].get())));
            case "atan2":
               return need(name, in, 2, () -> Math.toDegrees(Math.atan2(in[0].get(), in[1].get())));
            case "ceil":
               return need(name, in, 1, () -> Math.ceil(in[0].get()));
            case "clamp":
               return need(name, in, 3, () -> Math.max(in[1].get(), Math.min(in[2].get(), in[0].get())));
            case "cos":
               return need(name, in, 1, () -> Math.cos(Math.toRadians(in[0].get())));
            case "exp":
               return need(name, in, 1, () -> Math.exp(in[0].get()));
            case "floor":
               return need(name, in, 1, () -> Math.floor(in[0].get()));
            case "hermite_blend":
               return need(name, in, 1, () -> {
                  double t = in[0].get();
                  return 3.0 * t * t - 2.0 * t * t * t;
               });
            case "lerp":
               return need(name, in, 3, () -> {
                  double from = in[0].get();
                  return from + (in[1].get() - from) * in[2].get();
               });
            case "lerprotate":
               return need(name, in, 3, () -> {
                  double from = in[0].get();
                  double way = in[1].get() - from;
                  return from + (way - 360.0 * Math.floor((way + 180.0) / 360.0)) * in[2].get();
               });
            case "ln":
               return need(name, in, 1, () -> Math.log(in[0].get()));
            case "max":
               return need(name, in, 2, () -> Math.max(in[0].get(), in[1].get()));
            case "min":
               return need(name, in, 2, () -> Math.min(in[0].get(), in[1].get()));
            case "mod":
               return need(name, in, 2, () -> in[0].get() % in[1].get());
            case "pow":
               return need(name, in, 2, () -> Math.pow(in[0].get(), in[1].get()));
            case "random":
               return in.length == 0 ? RANDOM::nextDouble : need(name, in, 2, () -> {
                  double from = in[0].get();
                  return from + (in[1].get() - from) * RANDOM.nextDouble();
               });
            case "random_integer":
               return need(name, in, 2, () -> {
                  double from = Math.ceil(in[0].get());
                  return from + Math.floor(RANDOM.nextDouble() * (Math.floor(in[1].get()) - from + 1.0));
               });
            case "round":
               return need(name, in, 1, () -> Math.floor(in[0].get() + 0.5));
            case "sin":
               return need(name, in, 1, () -> Math.sin(Math.toRadians(in[0].get())));
            case "sqrt":
               return need(name, in, 1, () -> Math.sqrt(in[0].get()));
            case "trunc":
               return need(name, in, 1, () -> (double)(long)in[0].get());
            default:
               throw new IllegalArgumentException("there is no function math." + name);
         }
      }

      private static Formula need(String name, Formula[] in, int count, Formula result) {
         if (in.length != count) {
            throw new IllegalArgumentException("math." + name + " needs " + count + (count == 1 ? " value" : " values") + " in its brackets");
         }

         return result;
      }
   }
}
