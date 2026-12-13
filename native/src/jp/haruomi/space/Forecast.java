package jp.haruomi.space;

/** City centres only. The app never requests the device's location. */
final class Forecast {
    static final String[] CITIES={"名古屋","札幌","仙台","東京","横浜","静岡","岐阜","津","京都","大阪","神戸","広島","福岡","那覇"};
    private static final String[] POSITION={"35.18,136.91","43.06,141.35","38.27,140.87","35.69,139.69",
        "35.44,139.64","34.98,138.38","35.42,136.76","34.73,136.51","35.01,135.77","34.69,135.50",
        "34.69,135.20","34.39,132.46","33.59,130.40","26.21,127.68"};
    static int city(int id){return id>=0&&id<CITIES.length?id:0;}
    static String url(int id){
        String[] xy=POSITION[city(id)].split(",");
        return "https://api.open-meteo.com/v1/forecast?latitude="+xy[0]+"&longitude="+xy[1]
            +"&current=temperature_2m,weather_code,is_day&temperature_unit=celsius&timeformat=unixtime";
    }
    static String name(int code){
        if(code==0||code==1)return "晴れ";
        if(code==2)return "薄曇り";
        if(code==3)return "曇り";
        if(code==45||code==48)return "霧";
        if((code>=71&&code<=77)||code==85||code==86)return "雪";
        if(code==95||code==96||code==99)return "雷雨";
        if((code>=51&&code<=67)||(code>=80&&code<=82))return "雨";
        return "";
    }
    static boolean usable(int city,int cachedCity,long now,long sample){
        return city==cachedCity&&sample>0&&sample<=now+900000&&now-sample<3*3600000L;
    }
}
