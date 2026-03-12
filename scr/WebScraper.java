import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.select.Elements;

public class WebScraper {

    public static void main(String[] args) {

        try {

            String url = "https://news.ycombinator.com/";

            Document doc = Jsoup.connect(url).get();

            Elements titles = doc.select(".titleline > a");

            System.out.println("Latest Headlines:\n");

            titles.forEach(title -> {
                System.out.println(title.text());
            });

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}