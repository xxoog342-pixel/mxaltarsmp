package net.altarsmp.legendaries.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class Text {
   private static final MiniMessage MM = MiniMessage.miniMessage();
   private static final String SMALL = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱѕᴛᴜᴠᴡʏᴢ";
   private static final String NORMAL = "abcdefghijklmnopqrsstuvwyz";

   private Text() {
   }

   public static Component parse(String s) {
      if (s == null) {
         s = "";
      }

      return ((TextComponent)Component.empty().decoration(TextDecoration.ITALIC, false)).append(MM.deserialize(legacyToMini(s)));
   }

   public static String cleanName(String display) {
      if (display == null) {
         return "";
      } else {
         String s = display.replaceAll("(?i)&l", "").replaceAll("(?i)</?(bold|b)>", "");
         StringBuilder out = new StringBuilder(s.length());
         boolean converted = false;

         for(int i = 0; i < s.length(); ++i) {
            char c = s.charAt(i);
            int k = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱѕᴛᴜᴠᴡʏᴢ".indexOf(c);
            if (k >= 0) {
               out.append("abcdefghijklmnopqrsstuvwyz".charAt(k));
               converted = true;
            } else {
               out.append(c);
            }
         }

         if (!converted) {
            return out.toString();
         } else {
            StringBuilder t = new StringBuilder(out.length());
            boolean inTag = false;
            boolean startWord = true;

            for(int i = 0; i < out.length(); ++i) {
               char c = out.charAt(i);
               if (c == '<') {
                  inTag = true;
               }

               if (inTag) {
                  t.append(c);
                  if (c == '>') {
                     inTag = false;
                  }
               } else if (c == '&' && i + 1 < out.length()) {
                  StringBuilder var10000 = t.append(c);
                  ++i;
                  var10000.append(out.charAt(i));
               } else if (Character.isLetter(c)) {
                  t.append(startWord ? Character.toUpperCase(c) : c);
                  startWord = false;
               } else {
                  t.append(c);
                  startWord = c == ' ' || c == '-';
               }
            }

            return t.toString();
         }
      }
   }

   public static String plain(String s) {
      return PlainTextComponentSerializer.plainText().serialize(parse(s));
   }

   public static String plain(Component c) {
      return PlainTextComponentSerializer.plainText().serialize(c);
   }

   private static String legacyToMini(String s) {
      StringBuilder sb = new StringBuilder(s.length() + 16);

      for(int i = 0; i < s.length(); ++i) {
         char c = s.charAt(i);
         if (c == '&' && i + 13 < s.length() + 0 && Character.toLowerCase(s.charAt(i + 1)) == 'x') {
            String hex = hexRun(s, i + 2);
            if (hex != null) {
               sb.append("<reset><#").append(hex).append('>');
               i += 13;
               continue;
            }
         }

         if (c == '&' && i + 1 < s.length()) {
            String tag = tag(Character.toLowerCase(s.charAt(i + 1)));
            if (tag != null) {
               sb.append(tag);
               ++i;
               continue;
            }
         }

         sb.append(c);
      }

      return sb.toString();
   }

   private static String hexRun(String s, int from) {
      if (from + 12 > s.length()) {
         return null;
      } else {
         StringBuilder h = new StringBuilder(6);

         for(int k = 0; k < 6; ++k) {
            char amp = s.charAt(from + k * 2);
            char d = s.charAt(from + k * 2 + 1);
            if (amp != '&' || Character.digit(d, 16) < 0) {
               return null;
            }

            h.append(d);
         }

         return h.toString();
      }
   }

   private static String tag(char k) {
      String var10000;
      switch (k) {
         case '0':
            var10000 = "<reset><black>";
            break;
         case '1':
            var10000 = "<reset><dark_blue>";
            break;
         case '2':
            var10000 = "<reset><dark_green>";
            break;
         case '3':
            var10000 = "<reset><dark_aqua>";
            break;
         case '4':
            var10000 = "<reset><dark_red>";
            break;
         case '5':
            var10000 = "<reset><dark_purple>";
            break;
         case '6':
            var10000 = "<reset><gold>";
            break;
         case '7':
            var10000 = "<reset><gray>";
            break;
         case '8':
            var10000 = "<reset><dark_gray>";
            break;
         case '9':
            var10000 = "<reset><blue>";
            break;
         case ':':
         case ';':
         case '<':
         case '=':
         case '>':
         case '?':
         case '@':
         case 'A':
         case 'B':
         case 'C':
         case 'D':
         case 'E':
         case 'F':
         case 'G':
         case 'H':
         case 'I':
         case 'J':
         case 'K':
         case 'L':
         case 'M':
         case 'N':
         case 'O':
         case 'P':
         case 'Q':
         case 'R':
         case 'S':
         case 'T':
         case 'U':
         case 'V':
         case 'W':
         case 'X':
         case 'Y':
         case 'Z':
         case '[':
         case '\\':
         case ']':
         case '^':
         case '_':
         case '`':
         case 'g':
         case 'h':
         case 'i':
         case 'j':
         case 'p':
         case 'q':
         default:
            var10000 = null;
            break;
         case 'a':
            var10000 = "<reset><green>";
            break;
         case 'b':
            var10000 = "<reset><aqua>";
            break;
         case 'c':
            var10000 = "<reset><red>";
            break;
         case 'd':
            var10000 = "<reset><light_purple>";
            break;
         case 'e':
            var10000 = "<reset><yellow>";
            break;
         case 'f':
            var10000 = "<reset><white>";
            break;
         case 'k':
            var10000 = "<obfuscated>";
            break;
         case 'l':
            var10000 = "<bold>";
            break;
         case 'm':
            var10000 = "<strikethrough>";
            break;
         case 'n':
            var10000 = "<underlined>";
            break;
         case 'o':
            var10000 = "<italic>";
            break;
         case 'r':
            var10000 = "<reset>";
      }

      return var10000;
   }
}
