package com.hanan_bhatti.cobalt.media

/** The installed app ID is the embed identity required by YouTube's WebView integration. */
internal object YouTubeEmbed {
    fun allowNavigation(url: android.net.Uri, mainFrame: Boolean): Boolean {
        if (mainFrame || url.scheme != "https") return false
        val host = url.host?.lowercase(java.util.Locale.ROOT) ?: return false
        return host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtube-nocookie.com" || host.endsWith(".youtube-nocookie.com")
    }

    fun origin(applicationId: String): String {
        require(Regex("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+").matches(applicationId))
        return "https://${applicationId.lowercase(java.util.Locale.ROOT)}"
    }

    fun html(videoId: String, applicationId: String, ambientHero: Boolean = false): String {
        require(Regex("[A-Za-z0-9_-]{11}").matches(videoId))
        val origin = origin(applicationId)
        val playerVars = if (ambientHero) {
            "{origin:'$origin',playsinline:1,autoplay:1,mute:1,controls:0,fs:0,rel:0,loop:1,playlist:'$videoId',iv_load_policy:3,disablekb:1}"
        } else {
            "{origin:'$origin',playsinline:1,controls:1,fs:0,rel:0}"
        }
        val coverSizing = if (ambientHero) {
            """
              var cw=Math.max(w,Math.ceil(h*16/9)),ch=Math.max(h,Math.ceil(w*9/16));
              var left=Math.round((w-cw)/2),top=Math.round((h-ch)/2);
              var p=document.getElementById('player');
              if(p){p.style.left=left+'px';p.style.top=top+'px';p.style.width=cw+'px';p.style.height=ch+'px';}
              if(cobaltPlayer&&cobaltPlayer.setSize)cobaltPlayer.setSize(cw,ch);
            """.trimIndent()
        } else {
            """
              var p=document.getElementById('player');
              if(p){p.style.width=w+'px';p.style.height=h+'px';}
              if(cobaltPlayer&&cobaltPlayer.setSize)cobaltPlayer.setSize(w,h);
            """.trimIndent()
        }
        val bgCss = if (ambientHero) "transparent" else "#000"
        return """
            <!doctype html><html><head>
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <meta name="referrer" content="strict-origin-when-cross-origin">
            <link rel="preconnect" href="https://www.youtube.com">
            <link rel="preconnect" href="https://www.youtube-nocookie.com">
            <link rel="preconnect" href="https://i.ytimg.com">
            <link rel="preconnect" href="https://www.google.com">
            <link rel="dns-prefetch" href="https://www.youtube.com">
            <link rel="dns-prefetch" href="https://i.ytimg.com">
            <style>html,body{margin:0;overflow:hidden;background:$bgCss}#player{position:fixed;left:0;top:0;border:0;pointer-events:${if (ambientHero) "none" else "auto"}}</style>
            </head><body><div id="player"></div><script>
            var cobaltPlayer;
            // A WebView in a scrolling Compose layout can resolve percentage/vh heights to zero.
            function cobaltSizePlayer(){
              var w=window.innerWidth,h=window.innerHeight;
              if(w>0&&h>0){
                document.documentElement.style.height=h+'px';document.body.style.height=h+'px';
                $coverSizing
              }
            }
            window.addEventListener('resize',cobaltSizePlayer);
            function onYouTubeIframeAPIReady(){
              cobaltSizePlayer();
              cobaltPlayer=new YT.Player('player',{
                videoId:'$videoId',width:window.innerWidth,height:window.innerHeight,
                playerVars:$playerVars,
                events:{
                  onReady:function(){cobaltSizePlayer();CobaltTrailer.ready();},
                  onStateChange:function(e){CobaltTrailer.state(e.data);},
                  onError:function(e){CobaltTrailer.error(e.data);}
                }
              });
            }
            </script><script src="https://www.youtube.com/iframe_api"></script></body></html>
        """.trimIndent()
    }
}
